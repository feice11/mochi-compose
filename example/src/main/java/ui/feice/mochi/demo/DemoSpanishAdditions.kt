// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

internal val spanishStringsAdditions = mapOf(
    "按住左侧的箭头试试。右侧的分享和新建按钮是另一组。" to
        "Mantén pulsada una flecha de la izquierda. Compartir y Añadir forman otro grupo a la derecha.",
    "轻点最右侧的箭头打开菜单。选择一项或轻点菜单外即可关闭。" to
        "Toca la flecha del extremo derecho para abrir el menú. Elige una opción o toca fuera para cerrarlo.",
    "轻点「全选」选中三项，再轻点「取消」或「删除」清除选择。" to
        "Toca Todo para seleccionar los tres elementos. Toca Salir o Borrar para quitar la selección.",
    "在底部搜索框中输入文字，轻点清除按钮即可清空。" to
        "Escribe en el campo de búsqueda inferior. Toca el botón de borrar para vaciarlo.",
    "轻点任一输入框打开键盘。用箭头切换输入框，轻点「完成」收起键盘。" to
        "Toca un campo para abrir el teclado. Usa las flechas para cambiar de campo y toca Listo para cerrar el teclado.",
    "直接使用当前源码" to "Usar el código integrado",
    "合并拉取请求后，可以立即在这个仓库中测试。在本仓库的 app 模块的 build.gradle.kts 中引用这两个项目模块，然后同步 Gradle。仓库内的 example 模块已使用这种方式。" to
        "Tras integrar la solicitud de cambios, puedes probarla directamente en esta copia del repositorio. Añade estas dependencias al build.gradle.kts de tu módulo de aplicación y sincroniza Gradle. El módulo example del repositorio ya usa esta configuración.",
    "应用接入指南" to "Guía de integración",
    "依赖配置" to "Configurar dependencias",
    "在应用的 Gradle 配置中添加这两个模块。在 gradle.properties 中，将 mochiVersion 设为包含这些改动的已发布版本。从源码构建时，可参考仓库中的 MochiAppStarter.kt。" to
        "Añade estos módulos a las dependencias de Gradle de tu app. En gradle.properties, asigna a mochiVersion una versión publicada que incluya estos cambios. Para compilar desde el código fuente, consulta MochiAppStarter.kt en el repositorio.",
    "按下时的玻璃拇指" to "Efecto de cristal al pulsar",
    "在应用根部设置一次 iOS 主题。在 Android 13 及更高版本中，启用液态玻璃与折射后，按住开关或滑块即可透过拇指看到轨道，松手后恢复实色。" to
        "Aplica el tema iOS una vez en la raíz de la app. En Android 13 o posterior, con el cristal líquido y la refracción activados, pulsa un interruptor o un deslizador para ver la pista a través del control. Al soltarlo, recupera su color sólido.",
    "页面间共享操作" to "Compartir una acción entre páginas",
    "在两个页面的顶栏中，为同一操作使用相同的 navId。MochiNavHost 在推入与返回时连接这两个按钮。MochiBackButton 自动使用当前导航栈。" to
        "Usa el mismo navId para una acción presente en ambas barras superiores. MochiNavHost conecta los botones al abrir una página o volver. MochiBackButton utiliza la pila de navegación actual.",
    "可搜索的列表与网格" to "Lista y cuadrícula con búsqueda",
    "目录数据与筛选逻辑属于你的应用。为每个项目提供稳定的 ID、本地化标题和搜索别名。列表与网格共享查询和结果，点按时把 ID 交给导航。" to
        "Tu app proporciona el catálogo y la lógica de búsqueda. Asigna a cada elemento un ID estable, un título traducido y términos de búsqueda alternativos. Ambas vistas comparten los resultados y envían el ID seleccionado a la navegación.",
    "Siri 风格边缘光" to "Resplandor de borde Siri",
    "把光效放在页面或面板内容的上方，使其与容器同宽同高。visible 控制发光的时间，Siri 调色板提供边缘颜色。" to
        "Coloca el resplandor sobre el contenido de una página o un panel y ajústalo al tamaño del contenedor. Usa visible para controlar cuándo aparece y la paleta Siri para darle color.",
    "显示代码" to "Ver código",
    "隐藏代码" to "Ocultar código",
    "毛玻璃" to "Esmerilado",
    "渐变模糊" to "Desenfoque gradual",
    "实色渐隐" to "Fundido sólido",
    "半透明渐隐" to "Fundido translúcido",
    "顶栏样式" to "Estilo de barra superior",
    "形状与变形" to "Formas y transformaciones",
    "原图" to "Original",
    "已选择分享原图" to "Se compartirá el original",
    "缩略图" to "Miniatura",
    "已选择分享缩略图" to "Se compartirá la miniatura",
    "排序" to "Ordenar",
    "系统尚未报告可用的 HDR 亮度余量，高光可能和普通白色一样亮。" to
        "El sistema aún no ha indicado el margen de brillo HDR. Los reflejos pueden verse igual que el blanco normal.",
    "亮度余量是屏幕当前报告的 HDR 与 SDR 白色亮度比。" to "El margen de brillo es la relación actual entre el blanco HDR y el blanco SDR de la pantalla.",
    "示例笔记已全部删除。" to "Se eliminaron todas las notas de ejemplo.",
    "恢复示例" to "Restaurar ejemplos",
    "打开下一页" to "Abrir la página siguiente",
    "打开侧边栏" to "Abrir la barra lateral",
    "后退" to "Atrás",
    "前进" to "Adelante",
    "更多" to "Más",
    "折射" to "Refracción",
    "仅显示悬浮控件" to "Solo controles flotantes",
    "Nothing 配色" to "Colores Nothing",
    "玻璃光学" to "Óptica del vidrio",
    "iOS 26 菜单（估计）" to "Menú iOS 26 (aprox.)",
    "iOS 27 玻璃菜单" to "Menú de vidrio iOS 27",
    "M3E 表现力（快）" to "M3E expresivo (rápido)",
    "M3E 表现力（默认）" to "M3E expresivo (normal)",
    "M3E 表现力（慢）" to "M3E expresivo (lento)",
    "M3 标准" to "M3 estándar",
    "果冻" to "Gelatina",
    "M3 Emphasized 缓动" to "M3 suavizado enfático",
    "iOS smooth" to "iOS suave",
    "iOS snappy" to "iOS ágil",
    "iOS bouncy" to "iOS con rebote",
    "Tonal" to "Tonal",
    "Expressive" to "Expresivo",
    "Vibrant" to "Vibrante",
    "Neutral" to "Neutro",
    "更新内容" to "Novedades",
    "按钮组调节" to "Editor de grupos de botones",
    "在按钮组实验区调节玻璃选择器的按压缩放与折射，按住已选标签并拖动，然后复制 Kotlin 代码。" to
        "Ajusta la escala y la refracción del selector de cristal en el editor de grupos. Mantén pulsada la pestaña activa, arrastra y copia el código Kotlin.",
    "浏览与搜索" to "Explorar y buscar",
    "轻点搜索旁的视图按钮，选择列表或网格。试着搜索 Siri。" to
        "Toca el botón junto a Buscar y elige Lista o Cuadrícula. Prueba a buscar Siri.",
    "可选主题" to "Temas",
    "试试 Studio 的金色，或选择 Mochi、Nothing 和 iOS。" to "Prueba los tonos dorados de Studio o elige Mochi, Nothing o iOS.",
    "三种界面语言" to "Tres idiomas",
    "在英语、西班牙语和简体中文之间切换。" to "Elige entre inglés, español y chino simplificado.",
    "玻璃滑块" to "Controles de cristal",
    "在 iOS 外观开启液态玻璃与折射，按住开关或拖动滑条。" to "En iOS, elige Liquid Glass y Refracción. Mantén pulsado el interruptor o arrastra el deslizador.",
    "灵动的图标" to "Vistas previas animadas",
    "轻点图标预览，在描边和实心之间切换。" to
        "Toca un icono en la vista previa para alternar entre contorno y relleno.",
    "清晰的按钮文字" to "Contraste de los botones",
    "试试染色玻璃按钮，文字会根据底色调整。" to "Prueba Tintado. El texto se adapta al color de fondo.",
    "悬浮顶栏控件" to "Controles flotantes",
    "在外观中开启仅显示悬浮控件。" to "En Apariencia, activa Solo controles flotantes.",
    "照片融入相册" to "Fusión de fotos",
    "将照片拖近相册后松手，照片随即缩入相册。" to "Arrastra una foto hasta el álbum y suéltala para fusionarla.",
    "开发者寄语" to "Nota del desarrollador",
    "谢谢你试用 Mochi。打开上面的示例就能亲手体验，在自己的 Compose 应用中也能使用同一套控件。" to
        "Gracias por probar Mochi. Abre cualquiera de los ejemplos y usa esos mismos controles en tu propia app de Compose.",
    "在应用根部启用 iOS 玻璃主题。开关和滑条会自动继承按压效果。" to
        "Activa el tema de cristal de iOS en la raíz de la app. Los interruptores y deslizadores heredarán el efecto al pulsarlos.",
    "目录列表视图" to "Vista de lista del catálogo",
    "目录网格视图" to "Vista de cuadrícula del catálogo",
    "使用目录顶部的视图按钮切换列表与网格，也可以在此搜索。" to
        "Usa el botón de vista del catálogo para alternar entre lista y cuadrícula, o busca una de las dos vistas aquí.",
)
