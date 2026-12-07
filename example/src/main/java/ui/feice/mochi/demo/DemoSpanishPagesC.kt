// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:standard:max-line-length", "ktlint:standard:binary-expression-wrapping")

package ui.feice.mochi.demo

internal val spanishStringsPagesC: Map<String, String> = mapOf(
    // theme/ThemeTab.kt
    "丰富" to "Intensa",
    "触感档位" to "Nivel de vibración",
    "融合张力" to "Tensión líquida",
    "控件粘连或拉断时反馈" to "Vibra cuando los controles se unen o se separan",
    "交互音效" to "Sonidos de interacción",
    "随系统触摸提示音与静音状态启停" to "Sigue los sonidos táctiles y el modo silencio del sistema",
    "音效音量" to "Volumen de los sonidos",
    "触感与音效实验室" to "Laboratorio de vibración y sonido",
    "小米高清" to "Xiaomi HD",
    "Android 16 包络" to "Envolvente de Android 16",
    "组合原语" to "Primitivas de composición",
    "系统视图" to "Vista del sistema",
    "关闭所有控件的触感反馈。" to "Desactiva la respuesta háptica de todos los controles.",
    "滚动触底、无刻度滑块和轻点展开也会有轻微震动。" to "También vibra levemente al llegar al borde del desplazamiento, al mover deslizadores sin marcas y al tocar para expandir.",
    "只在切换开关、拨动滚筒和越过阈值时震动。" to "Solo vibra al cambiar interruptores, girar ruedas y superar umbrales.",
    // about/AboutPage.kt
    "内置矢量图标" to "Iconos vectoriales integrados",
    // about/WhatsNewSheet.kt
    "在按钮组实验区调节玻璃选择器的按压缩放与折射，按住已选标签并拖动，然后复制 Kotlin 代码。" to "Ajusta la escala al pulsar y la refracción del selector de cristal en el editor de grupos de botones. Mantén pulsada la etiqueta seleccionada, arrástrala y copia el código Kotlin.",
    "轻点搜索旁的视图按钮，选择列表或网格。试着搜索 Siri。" to "Toca el botón de vista junto a Buscar para elegir lista o cuadrícula. Prueba a buscar Siri.",
    "轻点图标预览，在描边和实心之间切换。" to "Toca la vista previa de un icono para alternar entre contorno y relleno.",
    "谢谢你试用 Mochi。打开上面的示例就能亲手体验，在自己的 Compose 应用中也能使用同一套控件。" to "Gracias por probar Mochi. Abre cualquiera de los ejemplos y usa esos mismos controles en tu propia app de Compose.",
    "在应用根部启用 iOS 玻璃主题。开关和滑条会自动继承按压效果。" to "Activa el tema de cristal de iOS en la raíz de la app. Los interruptores y deslizadores heredarán el efecto al pulsarlos.",
    // about/ImplementationGuide.kt
    "合并拉取请求后，可以立即在这个仓库中测试。在本仓库的 app 模块的 build.gradle.kts 中引用这两个项目模块，然后同步 Gradle。仓库内的 example 模块已使用这种方式。" to "Cuando se integre la solicitud de extracción, podrás probarla en este repositorio. Haz referencia a los dos módulos del proyecto en el build.gradle.kts del módulo app y sincroniza Gradle. El módulo example del repositorio ya funciona así.",
    "在应用的 Gradle 配置中添加这两个模块。在 gradle.properties 中，将 mochiVersion 设为包含这些改动的已发布版本。从源码构建时，可参考仓库中的 MochiAppStarter.kt。" to "Añade los dos módulos a la configuración de Gradle de tu app. En gradle.properties, define mochiVersion con una versión publicada que incluya estos cambios. Si compilas desde el código fuente, consulta MochiAppStarter.kt en el repositorio.",
    "在应用根部设置一次 iOS 主题。在 Android 13 及更高版本中，启用液态玻璃与折射后，按住开关或滑块即可透过拇指看到轨道，松手后恢复实色。" to "Define el tema de iOS una vez en la raíz de la app. En Android 13 o posterior, con Liquid Glass y la refracción activados, al mantener pulsado un interruptor o deslizador se ve la pista a través del control, que vuelve a ser opaco al soltarlo.",
    "在两个页面的顶栏中，为同一操作使用相同的 navId。MochiNavHost 在推入与返回时连接这两个按钮。MochiBackButton 自动使用当前导航栈。" to "Usa el mismo navId para la misma acción en las barras superiores de ambas páginas. MochiNavHost conecta los dos botones al avanzar y al volver. MochiBackButton usa automáticamente la pila de navegación actual.",
    "目录数据与筛选逻辑属于你的应用。为每个项目提供稳定的 ID、本地化标题和搜索别名。列表与网格共享查询和结果，点按时把 ID 交给导航。" to "Los datos del catálogo y la lógica de filtrado pertenecen a tu app. Da a cada elemento un ID estable, un título traducido y alias de búsqueda. La lista y la cuadrícula comparten la consulta y los resultados, y pasan el ID a la navegación al tocar.",
    "把光效放在页面或面板内容的上方，使其与容器同宽同高。visible 控制发光的时间，Siri 调色板提供边缘颜色。" to "Coloca el resplandor sobre el contenido de la página o el panel, con el mismo tamaño que su contenedor. visible controla cuándo brilla y la paleta Siri aporta los colores del borde.",
    // DemoNotice.kt
    "Mochi 还在早期，这个应用用来展示组件库。部分页面可能卡顿、掉帧或显示不正确。" to "Mochi está en una fase temprana de desarrollo. Esta app muestra sus componentes. Algunas pantallas pueden verse entrecortadas o mostrarse de forma incorrecta.",
    // catalog/CatalogSearch.kt
    "使用目录顶部的视图按钮切换列表与网格，也可以在此搜索。" to "Usa el botón de vista del catálogo para alternar entre lista y cuadrícula, o busca una de las dos vistas aquí.",
    // pages/PopoverPage.kt
    "已用 46.2 GB，共 128 GB。照片占得最多，可以在设置里打开「优化存储」。" to "Se usan 46,2 GB de 128 GB. Las fotos ocupan más espacio. Puedes activar «Optimizar almacenamiento» en Ajustes.",
    // pages/SidebarPage.kt
    "可以考虑近郊的湿地公园：路程一小时内，步道平缓，适合老人小孩。" to "Prueba con un parque de humedales a menos de una hora en auto. Sus senderos suaves son aptos para niños y personas mayores.",
    "先定「多久停稳」，再定「要不要回弹」：不回弹用 1，轻微回弹用 0.8 左右。" to "Decide primero cuánto debe tardar en estabilizarse y luego cuánto rebote quieres. Usa 1 para evitar el rebote o cerca de 0,8 para uno suave.",
    "先炒蛋，盛出；再炒番茄出汁，最后把蛋倒回去。" to "Cocina primero los huevos y resérvalos. Saltea los tomates hasta que suelten su jugo y vuelve a incorporar los huevos.",
    "物体本身暗示它可以怎样被使用，比如门把手暗示「拉」。" to "Las características de un objeto sugieren cómo usarlo. Por ejemplo, el tirador de una puerta invita a tirar de él.",
    // pages/TextInputPage.kt
    "12 KB，今天 09:41" to "12 KB, hoy a las 9:41",
    // pages/ToolbarPage.kt
    "按住左侧的箭头试试。右侧的分享和新建按钮是另一组。" to "Mantén pulsada una flecha de la izquierda. Compartir y Añadir forman otro grupo a la derecha.",
    "轻点最右侧的箭头打开菜单。选择一项或轻点菜单外即可关闭。" to "Toca la flecha del extremo derecho para abrir el menú. Elige una opción o toca fuera para cerrarlo.",
    "轻点「全选」选中三项，再轻点「取消」或「删除」清除选择。" to "Toca Todo para seleccionar los tres elementos. Toca Salir o Borrar para quitar la selección.",
    "在底部搜索框中输入文字，轻点清除按钮即可清空。" to "Escribe en el campo de búsqueda inferior. Toca el botón de borrar para vaciarlo.",
    "轻点任一输入框打开键盘。用箭头切换输入框，轻点「完成」收起键盘。" to "Toca un campo para abrir el teclado. Usa las flechas para cambiar de campo y toca Listo para cerrar el teclado.",
    "清晨从山脚出发，雾还没散，石阶两边的竹林滴着水。走到半山腰的茶亭歇了一会儿，老板泡了一壶今年的明前龙井，山风一吹，整个人都醒了。下山时太阳出来，林子里全是光斑。" to "Salimos al amanecer desde el pie de la montaña. Aún había niebla y el bambú goteaba a ambos lados de los escalones de piedra. A mitad de la subida descansamos en un pabellón de té. El dueño nos preparó un Longjing de la primera cosecha del año, y la brisa de la montaña terminó de despertarnos. Al bajar ya había salido el sol y la luz se filtraba entre los árboles.",
)
