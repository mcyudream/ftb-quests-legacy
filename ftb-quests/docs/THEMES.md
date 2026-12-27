# FTB Quests 任务书主题

点击「任务书主题」的调色板图标打开列表。带顶栏的主题将入口放在右上角，经典主题在右下角。每行右侧可预览边框、画布和进度色。个人选择会立即应用并保存到客户端。「使用整合包默认主题」会清空个人选择。

| 主题 ID | 风格 |
| --- | --- |
| `ftbquests:classic` | 经典方格、图标章节栏、居中详情 |
| `ftbquests:observatory` | 深空观测台。蓝黑测绘网格、青色进度条、折角连线、右侧详情 |
| `ftbquests:field_journal` | 山野手记。沙色等高线地图、松绿导航、琥珀色奖励标题、居中详情 |
| `ftbquests:cloud_harbor` | 云港图册。浮空港画布插画、珊瑚色节点高亮、右侧详情 |

## 整合包默认值

进入编辑模式，点击「任务书主题 → 编辑默认主题」，选择主题后点击「保存默认主题」。开启「锁定默认主题」时，所有玩家进入这本任务书都会使用指定主题。解锁后，原先保存的个人选择会继续生效。

任务书会将默认主题 ID 与锁定状态写进当前配置目录的 `file.snbt`（通常是 `config/ftbquests/normal/file.snbt`），并从服务端同步。将 `default_theme` 写为主题 ID、将 `theme_locked` 设为 `true` 也能在配置中锁定。服务端和客户端都使用同一构建，客户端需要安装对应的自定义主题文件或资源包。缺少指定文件的客户端会显示经典主题。

选择「使用客户端配置的默认主题」可清除任务书中的默认值和锁定。此时读取客户端 `config/ftbquests/client.cfg` 的 `visual` 段。整合包分发时将 `theme` 留空，玩家的个人选择会写入该项。

```cfg
visual {
    S:defaultTheme=ftbquests:observatory
    S:theme=
}
```

主题 ID 不可用时，客户端依次尝试整合包默认主题和经典主题。初始默认值为经典。打开主题列表，点击「重新加载主题」即可重读配置和样式文件。

带顶栏的主题会在宽侧栏中缩进显示任务书已有的子章节。点击父章节行末的箭头可以折叠或展开，进入子章节时，画布标题会在有足够空间时同时显示父章节名。经典主题和图标侧栏通过悬浮菜单显示子章节。子章节会沿用各自的可见性、进度、奖励提示和章节样式规则。

## 在配置目录创建主题

创建 `config/ftbquests/themes/copper_atlas.txt`，在 `defaultTheme` 中填写 `local:copper_atlas`。文件名使用小写字母、数字、下划线或连字符，开头用字母或数字。文本用 UTF-8。示例沿用深空观测台的控件样式，改成铜棕配色和点阵画布。

```text
[*]
theme_name: 铜灯档案
theme_parent: ftbquests:observatory
window: #211A18
navigation: #2E2320
surface: #392D29
raised: #493632
selection: #654535
outline: #93694A
accent: #E4AD78
signal: #FFD7A5
canvas_gradient_top: #231D20
canvas_gradient_bottom: #3D2B25
canvas_grid_style: dots
canvas_grid_spacing: 12
canvas_grid_color: #66E4AD78
chapter_sidebar_width: 140
chapter_header_height: 22
quest_view_placement: right
quest_view_width: 175
dependency_line_style: thin

[quest & #milestone]
quest_node_border: #FFD7A5
quest_started_color: #FCB473
```

`theme_parent` 指定继承的主题。省略时从经典的基础样式开始。`[*]` 定义默认值，章节或单个任务可按类型、标签、十六进制对象 ID 覆盖属性。示例的 `[quest & #milestone]` 适用于带 `milestone` 标签的任务。符号 `|` 表示任一选择器，`!` 取反。旧 `assets/ftbquests/ftb_quests_theme.txt` 依然参与加载，先合并其中的规则，再合并选中的主题。可用 `{{accent}}` 引用当前主题的全局变量。

## 在资源包分发主题与贴图

使用 Minecraft 1.12.2 的资源包格式。将以下文件加入资源包。

```text
assets/mypack/ftbquests_themes.json
assets/mypack/ftbquests/themes/copper_atlas.txt
assets/mypack/textures/gui/atlas_clouds.png
assets/mypack/lang/zh_cn.lang
```

索引内容为 `["copper_atlas"]`，主题 ID 为 `mypack:copper_atlas`。在该 TXT 的 `[*]` 中可写 `canvas_background: mypack:textures/gui/atlas_clouds.png; tile_size=128`。去掉 `tile_size` 会把贴图拉伸到画布。支持同时配置渐变底色、半透明像素贴图和任务图标。若 `theme_name` 填的是语言键，可在资源包语言文件中翻译。启用资源包后，Minecraft 的资源重载会刷新主题列表。

云港图册用 `canvas_map` 把浮岛固定到任务坐标系。绘制整张透明 PNG 时，以 `canvas_map_x` 和 `canvas_map_y` 指定图片中心，用 `canvas_map_width` 和 `canvas_map_height` 指定其覆盖的任务网格大小。图片会与节点一起平移和缩放。可以在某章节的 ID 选择器中填写地图素材，把任务放到图中的相应位置。`canvas_background` 适合铺天空或纸面底纹。

## 样式属性

颜色接受 `#RRGGBB`、`#AARRGGBB` 或 `transparent`。背景和图标接受颜色、资源位置及 FTB 图标组合语法。例如 `#253948; border=#65A1BA; border_round_edges` 会绘制带倒角边框的底板。

| 区域 | 属性 |
| --- | --- |
| 整体布局 | `book_layout` 可选 `framed`（顶栏、进度卡、画布缩放按钮与详情行）或 `classic`。`book_toolbar` 控制顶栏底板。可通过 `book_back_icon`、`book_search_icon`、`book_theme_icon` 和 `zoom_*_icon` 指定按钮图标。 |
| 画布 | `canvas_gradient_top`、`canvas_gradient_bottom`、`canvas_background`、`canvas_shade`、`canvas_grid_color`、`canvas_grid_style`（`lines` 或 `dots`）、`canvas_grid_spacing`（0 关闭，其余至少 6）。`canvas_image_aspect` 写入单张图片的宽高比即可按比例裁切，例如 1200×800 为 `1.5`。平铺贴图用 `tile_size`，保持宽高比选项为 0。 |
| 章节 | `chapter_sidebar_width`（20 为图标栏）、`chapter_row_height`、`chapter_header_height`（0 隐藏画布标题）、`chapter_header`、`chapter_progress_card`、`chapter_row`、`chapter_selected`、`navigation_background`、`progress_track`、`progress_fill`。栏宽、行高和标题高度取全局值。 |
| 详情 | `quest_view_placement`（`center` 或 `right`）、`quest_view_width`（右栏首选宽度）、`quest_view_background`、`quest_view_header`、`quest_view_title`、`quest_view_border`、`quest_view_scrim`、`tasks_text_color`、`rewards_text_color`。屏幕较窄时详情会居中，`full_screen_quest` 仍可控制全屏详情。 |
| 节点与连线 | `quest_node_scale`、`quest_node_fill`、`quest_node_inset`、`quest_node_border`、`quest_lock_icon`、`quest_locked_border`、`quest_locked_overlay`、`quest_selected_color`、`quest_hover_color`、`quest_started_color`、`quest_completed_color`。`dependency_line_style` 提供 `thin`（细直线）、`elbow`（折角线）、`textured`（旧贴图线），配合 `dependency_line_*_color` 和 `dependency_line_thickness` 调整状态色和粗细。 |
| 通用界面 | `text_color`、`hover_text_color`、`disabled_text_color`、`accent_color`、`button`、`hover_button`、`disabled_button`、`panel`、`context_menu`、`scroll_bar`、`text_box`、`editor_background`、`editor_preview_background`、`editor_selection_color`。 |

完整示例见 [深空观测台](../src/main/resources/assets/ftbquests/ftbquests/themes/observatory.txt)、[山野手记](../src/main/resources/assets/ftbquests/ftbquests/themes/field_journal.txt) 和 [云港图册](../src/main/resources/assets/ftbquests/ftbquests/themes/cloud_harbor.txt)。章节背景图和着色器绘制在主题画布上，可以继续用来定制个别章节。
