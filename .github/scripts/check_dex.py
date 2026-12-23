"""检查正式包里有没有寄存器类型错乱的方法。

R8 偶尔会给参数特别多的方法分错寄存器。这样的包能装能开，但一运行到那个类就被 ART 拒绝并闪退，
编译和单元测试都发现不了。这里按 ART 的规则粗略推一遍每个方法的寄存器类型，有冲突就失败。

用法：python .github/scripts/check_dex.py <apk> [<apk> ...]
"""
import glob
import os
import re
import subprocess
import sys
import tempfile
import zipfile


# R 引用 / N 32 位数 / 0 常量零 / L、H 64 位数的低高半 / X 冲突
def merge(a,b):
    if a==b: return a
    if {a,b}=={'0','N'}: return 'N'
    if {a,b}=={'0','R'}: return 'R'
    return 'X'
def desc(t): return 'W' if t in('J','D') else ('N' if t in 'ZBCSIF' else 'R')
PR=re.compile(r'\[*(?:L[^;]+;|[ZBCSIFJD])')
def effect(op,args):
    r=[int(x) for x in re.findall(r'\bv(\d+)',args.split('//')[0])]
    o=op.split('/')[0]; U=[];D=None
    if o.endswith(('-data','-payload')) or (not r and not o.startswith('invoke')): return U,D
    if o.startswith('filled'): return [],None
    if o.startswith('invoke'):
        m=re.search(r'\{(.*?)\}',args); rr=[int(x) for x in re.findall(r'v(\d+)',m[1])]
        if '..' in m[1]: rr=list(range(rr[0],rr[-1]+1))
        sg=re.search(r'\.[\w$<>\-]+:(\(.*?\))',args)
        if not sg: return [],None
        k=0
        if not op.startswith('invoke-static'):
            U.append((rr[0],'R')); k=1
        for p in PR.findall(sg[1][1:-1]):
            t=desc(p)
            U.append((rr[k],t)); k+=2 if t=='W' else 1
        return U,None
    if o in('if-eqz','if-nez'): U=[(r[0],'NR')]
    elif o in('if-eq','if-ne'): U=[(r[0],'NR'),(r[1],'NR')]
    elif re.match(r'if-(lt|ge|gt|le)z$',o): U=[(r[0],'N')]
    elif o.startswith('if-'): U=[(r[0],'N'),(r[1],'N')]
    elif o=='return': U=[(r[0],'N')]
    elif o=='return-wide': U=[(r[0],'W')]
    elif o in('return-object','throw','monitor-enter','monitor-exit'): U=[(r[0],'R')]
    elif o=='move': U=[(r[1],'N')];D=(r[0],'N')
    elif o=='move-wide': U=[(r[1],'W')];D=(r[0],'W')
    elif o=='move-object': U=[(r[1],'R')];D=(r[0],'R')
    elif o=='move-result': D=(r[0],'N')
    elif o=='move-result-wide': D=(r[0],'W')
    elif o in('move-result-object','move-exception','const-string','const-class','new-instance','const-method-handle'): D=(r[0],'R')
    elif o.startswith('const-wide'): D=(r[0],'W')
    elif o.startswith('const'): D=(r[0],'0' if re.search(r'#int 0\b',args) else 'N')
    elif o=='check-cast': U=[(r[0],'R')]
    elif o=='instance-of' or o=='array-length': U=[(r[1],'R')];D=(r[0],'N')
    elif o=='new-array': U=[(r[1],'N')];D=(r[0],'R')
    elif o.startswith('fill-array'): U=[(r[0],'R')]
    elif 'switch' in o: U=[(r[0],'N')]
    elif re.match(r'[isa](get|put)',o):
        k='W' if '-wide' in o else 'R' if '-object' in o else 'N'
        get='get' in o[:5]
        if o[0]=='s':
            if get: D=(r[0],k)
            else: U=[(r[0],k)]
        elif o[0]=='i':
            U=[(r[1],'R')]
            if get: D=(r[0],k)
            else: U.append((r[0],k))
        else:
            U=[(r[1],'R'),(r[2],'N')]
            if get: D=(r[0],k)
            else: U.append((r[0],k))
    elif o.startswith('cmp'):
        k='N' if 'float' in o else 'W'; U=[(r[1],k),(r[2],k)];D=(r[0],'N')
    elif '-to-' in o:
        a,b=o.split('-to-'); f=lambda t:'W' if t in('long','double') else 'N'; U=[(r[1],f(a))];D=(r[0],f(b))
    elif re.match(r'(neg|not)-',o):
        k='W' if o.endswith(('long','double')) else 'N'; U=[(r[1],k)];D=(r[0],k)
    elif re.match(r'(add|sub|rsub|mul|div|rem|and|or|xor|shl|shr|ushr)-',o):
        k='W' if '-long' in o or '-double' in o else 'N'; k2='N' if o.startswith(('sh','ush')) else k
        if '/2addr' in op: U=[(r[0],k),(r[1],k2)]
        elif 'lit' in op or o=='rsub-int': U=[(r[1],k)]
        else: U=[(r[1],k),(r[2],k2)]
        D=(r[0],k)
    return U,D
def ok(s,reg,t):
    v=s.get(reg)
    if v is None: return s.get('T',False)
    if t=='W' and v=='L' and s.get(reg+1) is None: return s.get('T',False)
    if t=='W': return v=='L' and s.get(reg+1)=='H'
    if t=='NR': return v in('N','R','0')
    return v in(t,'0')
def put(s,d):
    r,k=d
    if s.get(r)=='H': s[r-1]='X'
    e=r+1 if k=='W' else r
    if s.get(e)=='L': s[e+1]='X'
    if k=='W': s[r]='L'; s[r+1]='H'
    else: s[r]=k
def run(ins,init,tries,sw):
    idx={a:i for i,(a,_,_) in enumerate(ins)}; st={0:init}; q=[0]; bad={}
    eff=[effect(o,a) for _,o,a in ins]
    def flow(j,s):
        if j not in st: st[j]=dict(s); q.append(j); return
        o=st[j]; n={k:merge(o[k],s[k]) for k in o.keys()&s.keys() if k!='T'}
        if o.get('T') or s.get('T'): n['T']=True
        if n!=o: st[j]=n; q.append(j)
    n0=0
    while True:
      if not q:
        while n0<len(ins) and (n0 in st or 'data' in ins[n0][1] or 'nop' in ins[n0][1]): n0+=1
        if n0>=len(ins): break
        st[n0]={'T':True}; q.append(n0)
      while q:
        i=q.pop(); s=dict(st[i]); a,op,args=ins[i]
        for lo,hi,hs in (tries if re.match(r'invoke|[isa](get|put)|new-|throw|check-cast|const-(string|class)|monitor|array-l|(div|rem)-(int|long)|filled|fill|instance',op) else ()):
            if lo<=a<hi:
                for h in hs:
                    if h in idx: flow(idx[h],s)
        U,D=eff[i]
        b=[(r,t,s.get(r)) for r,t in U if not ok(s,r,t)]
        if b: bad[i]=(hex(a),op,args.strip()[:90],b)
        else: bad.pop(i,None)
        if D: put(s,D)
        nx=[]
        if op.startswith(('goto','if-')):
            m=re.search(r'([0-9a-f]{4,}) //',args)
            if m and int(m[1],16) in idx: nx.append(idx[int(m[1],16)])
        if 'switch' in op and not op.startswith('packed-switch-') : 
            for t in sw.get(a,[]):
                if t in idx: nx.append(idx[t])
        if not op.startswith(('goto','return','throw')) and i+1<len(ins): nx.append(i+1)
        for j in nx: flow(j,s)
    return list(bad.values()),len(st)


def check(apk, dexdump):
    total, bad = 0, []
    with zipfile.ZipFile(apk) as z, tempfile.TemporaryDirectory() as tmp:
        for n in z.namelist():
            if not re.match(r'classes\d*\.dex$', n):
                continue
            p = os.path.join(tmp, n)
            with open(p, 'wb') as f:
                f.write(z.read(n))
            for m in methods(dexdump, p):
                total += 1
                found = verify(*m[1:])
                if found:
                    bad.append((m[0], found))
    return total, bad


def methods(dexdump, dex):
    """逐个给出（方法名，参数类型，是否静态，寄存器数，指令，异常表）。"""
    pr = subprocess.Popen([dexdump, '-d', dex], stdout=subprocess.PIPE, text=True, errors='replace')
    name, ins, typ, static, regs, tries, cur, want = '', [], '', False, 0, [], None, False
    for l in pr.stdout:
        m = re.search(r"^\s+type\s+: '(\(.*)'", l)
        if m:
            if ins:
                yield name, typ, static, regs, ins, tries
            ins, tries, typ, want = [], [], m[1], True
        elif re.search(r'^\s+access\s+:', l):
            if want:
                static, want = 'STATIC' in l, False
        elif m := re.search(r'^\s+registers\s+: (\d+)', l):
            regs = int(m[1])
        elif m := re.match(r'^\s+0x([0-9a-f]+) - 0x([0-9a-f]+)\s*$', l):
            cur = (int(m[1], 16), int(m[2], 16), [])
            tries.append(cur)
        elif (m := re.match(r'^\s+(?:L[^;]+;|<any>) -> 0x([0-9a-f]+)', l)) and cur:
            cur[2].append(int(m[1], 16))
        elif m := re.search(r'\|\[[0-9a-f]+\] (.*)', l):
            name = m[1].strip()
        elif m := re.search(r'\|([0-9a-f]{4,}): (\S+)(.*)', l):
            ins.append((int(m[1], 16), m[2], m[3]))
    if ins:
        yield name, typ, static, regs, ins, tries
    if pr.wait():
        sys.exit('dexdump failed')


def verify(typ, static, regs, ins, tries):
    ps = PR.findall(typ[1:typ.index(')')])
    r = regs - sum(2 if x in 'JD' else 1 for x in ps) - (0 if static else 1)
    init = {}
    if not static:
        init[r] = 'R'
        r += 1
    for x in ps:
        put(init, (r, desc(x)))
        r += 2 if x in 'JD' else 1
    return run(ins, init, tries, {})[0]


def find_dexdump():
    sdk = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT') or os.path.expanduser('~/AppData/Local/Android/Sdk')
    found = sorted(glob.glob(os.path.join(sdk, 'build-tools', '*', 'dexdump*')))
    return found[-1] if found else sys.exit('dexdump not found; set ANDROID_HOME')


def self_test():
    # 引用当整数用必须报错，正常代码不能误报
    assert run([(0, 'const-string', ' v0, "a"'), (2, 'and-int/lit8', ' v1, v0, #int 1'), (4, 'return-void', '')], {}, [], {})[0]
    assert run([(0, 'const-wide/16', ' v0, #long 0'), (2, 'if-eqz', ' v0, 0004 // +0002'), (4, 'return-void', '')], {}, [], {})[0]
    assert not run([(0, 'const/4', ' v0, #int 0 // #0'), (1, 'if-eqz', ' v0, 0003 // +0002'), (3, 'return-object', ' v0')], {}, [], {})[0]


if __name__ == '__main__':
    self_test()
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    failed = False
    for apk in sys.argv[1:]:
        total, bad = check(apk, find_dexdump())
        print(f'{apk}: {total} methods, {len(bad)} with bad registers')
        for name, found in bad[:20]:
            print(' ', name[:160], found[:2])
        failed |= bool(bad) or total == 0
    sys.exit(1 if failed else 0)
