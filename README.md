# 旺财 (WangCai) - 宠物健康手账与数据记录系统

> **最新动态 (v3.0.0)**: 全面重构为鼠尾草绿极简原生 UI 与物理弹簧动效体系。新增旅行时间轴流水账、可左右滑动切换的月历与弹簧高亮框、交互式渐变柱状图与 1:1 积木/图标周期视图、二级扇形卡片录入浮层以及统一悬浮九键数字键盘，同时支持常见药品/零食专属图标与独立主色自动匹配。

可本地离线持久化，亦可一键与 Supabase 云端数据库双向同步。

## v3.0.0 新功能与交互升级

### 1. 视觉规范与物理动效
- **鼠尾草绿设计体系**：采用暖灰白底色（`#F7F8F6`）、纯白同心圆角卡片（外卡 `24dp` / 内轨道 `14dp` / 滑块 `11dp`）与鼠尾草绿主色（`#5E8073`），7 大记录类型（饮水、吃粮、排便、排尿、用药、零食、体重、驱虫）各自拥有独立语义色。
- **等宽数字与弹簧动画**：所有日期、时间、统计数值强制启用等宽数字（`tnum`）防止数值跳动；日历高亮框、周期滑块、卡片展开与扇形切换均采用原生 `Spring` 物理动效，列表与图表入场配备交错渐显。

### 2. 首页：月历看板 + 宠物档案 + 旅行时间轴
- **月历看板**：顶部展示宠物头像与「名字 · x岁y月」档案入口，点击可同时编辑宠物档案（昵称、品种、生日）及默认**食碗皮重 / 水碗皮重**；支持左右滑动切换月份与「本月」一键回跳，选中日期底层浅绿高亮框平滑滑行，格内聚合每日吃粮(`g`)、饮水(`ml`)与拉屎/撒尿彩色圆点。
- **旅行时间轴流水账**：左侧为 `48dp` 按类型分色的三行时间徽章（小时、`· ·`、分钟）与纵向连接细线；右侧为独立浮空卡片，展示记录标题、浅灰过程胶囊与右侧圆角结果瓷片；点击卡片平滑展开底部「实际添加时间」，并支持快捷「修改」与「删除」。

### 3. 统计页：多维图表与 1:1 积木视图
- **饮水消耗 (ml) & 吃粮消耗 (g)**：支持周 / 月 / 年弹簧滑块切换与汇总数值滚动动画；采用圆角微渐变柱状图、顶部统一对齐数值行与均值参考虚线，支持手指左右拖动跟手高亮查值并伴随微震动反馈。
- **排便与排尿**：周视图采用 1:1 无数字积木柱状图（0 次显示浅灰圆点），月/年视图采用分组圆角渐变柱状图，支持左右滑动查值。
- **用药与零食周期（合并大卡）**：每项独立配备 `天 / 月 / 年` 切换与「X天前 · 打卡」按钮（用药超 7 天未记录自动高亮暖琥珀色提醒）；近 14 天视图中，药品使用各自图标中心主色绘制 1:1 积木块，**猫条**与**小鱼干**直接以缩小后的专属小图标堆叠展示，点击任意天可查看真实用量。
- **体重与驱虫概览**：等高双列小卡，左列展示最新体重、较上次增减及备注；右列以简洁左右排版展示内驱 / 外驱距上次天数。
- **数据诊断保留**：页底保留「查看云端表 / 查看本地表」、操作日志与同步日志面板。

### 4. 「增加一条」二级扇形滑动卡片 & 统一九键悬浮输入
- **二级扇形卡片**：点击右下角 `+` 弹出底部浮层，内置 8 张一级扇形卡片（喝喝、吃吃、用药、零食、撒尿、拉屎、体重、驱虫），支持惯性左右拖拽、点击两侧卡片聚焦及 `< 名称 01/08 >` 切换；用药、零食、撒尿、拉屎、驱虫支持点击进入二级扇形（用药/零食末尾附带「新增药品/零食」），二级状态下点击卡片外区域或遮罩直接退回一级。
- **统一悬浮输入卡 + 定制九键键盘**：轻点居中卡片、触发按钮或统计页「打卡」按钮均可呼出居中悬浮输入卡；内置记录日期时间调整、吃吃/喝喝右上角 `未空 / 空碗` 切换与「设置碗重」快捷入口，以及不呼出系统软键盘的定制九键数字键盘。

### 5. 专属图标与名称自动匹配
- 内置化毛片、卵磷脂、牛磺酸、猫多维、猫尿通、猫微量、益生菌、赖氨酸、小鱼干与猫条专属图标，在扇形卡片、悬浮输入卡及每日时间轴记录中自动按名称匹配图标与对应主色。

## 核心功能与技术实现

### 1. 饮食与饮水追踪
- **实现方案**：Room 数据库实现增量式记录, 自动识别“ refill (加粮/水)”与“ consumption (进食/饮水)”动作，支持多食具（食碗、水碗）基准总重独立持久化。
- **技术栈**：Room Database + Kotlin Flow.

### 2. 详细的数据记录
- **实现方案**：自定义日历组件,支持双卡片设计（日历区 + 详情区），横竖屏ui自适应。
- **技术栈**：Jetpack Compose (Custom Grid Layout) + `rememberSaveable` 状态保持。

### 3. 数据可视
- **实现方案**：对体重、用药、拉撒、零食等数据进行实时运算。提供周、月、年三个维度的动态图表展示。
- **技术栈**：Vico Charts 3.3.0.

### 4. 数据云同步
- **实现方案**：集成 Supabase 云端后台, 通过 Ktor 网络客户端直接与 Supabase 通信，支持手动全量上传/下载以及增量同步。
- **技术栈**：Ktor 3.5.2 + Supabase + kotlinx.serialization.

### 5. 本地备份
- **实现方案**：支持将所有健康数据导出为 Excel (.xlsx) 文件，并支持文件导入恢复, 通过 WorkManager 在后台静默执行定期备份任务。
- **技术栈**：Apache POI 5.5.1 + WorkManager 2.11.2.

## 核心依赖版本 

| 模块/库 | 版本 | 说明 |
| :--- | :--- | :--- |
| **Jetpack Compose** | 2026.08.00 | UI 框架 (BOM) |
| **Kotlin** | 2.4.10 | 编程语言 (K2 编译器) |
| **Room** | 2.8.4 | 本地数据库 |
| **Ktor** | 3.5.2 | 网络请求 |
| **Vico** | 3.3.0 | 图表引擎 |
| **POI** | 5.5.1 | Excel 处理 |
| **WorkManager** | 2.11.2 | 后台任务 |

## Supabase 仓库配置与创建 (UUID 架构)

为了实现云端数据同步，您需要按照以下步骤在 Supabase 上配置您的后台：

### 1. 创建 Supabase 项目
1. 登录 [Supabase](https://supabase.com/)。
2. 进入 **Project Settings** -> **API** 页面，获取 `Project URL` 和 `service_role` 密钥。

### 2. 初始化数据库表 (SQL 脚本)
在 Supabase 控制台进入 **SQL Editor**，运行以下代码（注意：主键已全部迁移至 UUID）：

```sql
-- 1. 宠物档案
CREATE TABLE "public"."宠物档案" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "昵称" text NOT NULL,
    "品种" text,
    "生日" date,
    "记录时间" timestamp without time zone DEFAULT now()
);

-- 2. 体重记录
CREATE TABLE "public"."体重记录" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "体重" numeric NOT NULL,
    "备注" text,
    "记录时间" timestamp without time zone NOT NULL
);

-- 3. 拉撒记录
CREATE TABLE "public"."拉撒记录" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "拉撒类型" text NOT NULL,
    "拉撒形态" text,
    "记录时间" timestamp without time zone NOT NULL
);

-- 4. 药品库
CREATE TABLE "public"."药品库" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "药品名称" text NOT NULL,
    "剂量单位" text NOT NULL
);

-- 5. 用药打卡记录
CREATE TABLE "public"."用药打卡记录" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "药品名称" text NOT NULL,
    "用药剂量" numeric NOT NULL,
    "记录时间" timestamp without time zone NOT NULL,
    "药品编号" uuid REFERENCES "药品库"("编号") ON DELETE CASCADE
);

-- 6. 零食库
CREATE TABLE "public"."零食库" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "零食名称" text NOT NULL,
    "计量单位" text NOT NULL
);

-- 7. 零食打卡记录
CREATE TABLE "public"."零食打卡记录" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "零食名称" text NOT NULL,
    "喂食数量" numeric NOT NULL,
    "记录时间" timestamp without time zone NOT NULL,
    "零食编号" uuid REFERENCES "零食库"("编号") ON DELETE CASCADE
);

-- 8. 食具配置
CREATE TABLE "public"."食具配置" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "吃喝碗" text NOT NULL,
    "净重" numeric DEFAULT 0
);

-- 9. 饮食饮水记录
CREATE TABLE "public"."饮食饮水记录" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "吃喝方式" text NOT NULL,
    "动作" text NOT NULL,
    "变动数值" numeric NOT NULL,
    "上次总重" numeric DEFAULT 0,
    "记录时间" timestamp without time zone NOT NULL
);

-- 10. 驱虫记录
CREATE TABLE "public"."驱虫记录" (
    "编号" uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    "驱虫类型" text NOT NULL,
    "记录时间" timestamp without time zone NOT NULL
);
```

### 3. 在 App 中配置连接
1. 在 App 首页点击右上角头像，选择 **配置仓库**。
2. 按照以下格式粘贴您获取到的配置信息并保存即可。

---
**取之于咪，用之于喵。**
