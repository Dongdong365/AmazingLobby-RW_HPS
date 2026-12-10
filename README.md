# AmazingLobby — 人性化大厅插件！

这是一个支持：进服横幅（房主/玩家）、开局广播、定点报时、整点报时、进服时段问候、接管服务端内置进服/开局广播 的 **RW-HPS** 插件！

争做最棒善解人意的大厅插件。

## 快速上手

将插件安装到插件文件夹，启动服务器。

第一次启动会显示 

```
[WARN][Main] [AmazingLobby] 未检测到配置文件！已生成默认配置文件 E:\AIModels\rustedwarefareuplist\rtsuplist\CNKDNEXT2.3.1\data\plugins\data\amazinglobby\config.yml（来自内置模板或代码默认值）
```

按路径找到配置文件并打开。

根据注释简单编辑，编辑完成。控制台输入 `amazinglobby reload` 重载使配置生效.

享受。

## 入门篇

### 环境准备 

需要 RW-HPS 及其下游服务端

**注意！**

> **理论支持 `RW-HPS` 及其下游的服务器核心**
>
> CNKD-NEXT服务端：
>
> 无法收到插件回答：[更改日志记录等级](https://github.rustedsvrwiki.de5.net/rwhps/start/config-server/)
```
部分 `RW-HPS` 下游衍生服务端会将默认日志等级调整为 `WARN` 或其他较高等级。在此等级下，部分老旧插件、未针对对应分支做适配的插件，其加载完成、命令执行成功的 `INFO` 级提示会被过滤，无法在控制台输出。

若你使用的插件出现插件安装后命令执行成功但无反馈提示的情况，建议将配置中的日志等级改回 TRACK 后排查，以明确插件的正常提示使用的是何种信息等级。一般为 `INFO` 。

- [rustedsvrwiki - 铁锈战争开服教程](https://github.rustedsvrwiki.de5.net)
```
>
> 无法加载插件/插件锁：[为什么我的CNKD NEXT拒绝加载插件？（CNKD NEXT 插件锁 / Plugin Lock 批准流程）](https://github.rustedsvrwiki.de5.net/rwhps/extension/plugins/cnkdnext/plugin-sdk/)

### 安装

在 *电脑端* 右侧找到 `Releases` 并下载最新版本，解压到插件文件夹（默认为`RW-HPS根目录\data\plugins`）

### 设置

首次启动服务器

会显示 

```
[WARN][Main] [AmazingLobby] 未检测到配置文件！已生成默认配置文件 E:\AIModels\rustedwarefareuplist\rtsuplist\CNKDNEXT2.3.1\data\plugins\data\amazinglobby\config.yml（来自内置模板或代码默认值）
```

按路径找到配置文件并打开。

可对照[配置注解](#配置注解)逐步修改配置与文案。保存后，在服务端控制台输入 `amazinglobby reload` 使配置生效。

## 进阶篇

### 配置注解

#### chatfix

由于铁锈战争消息采用由下到上时间排序的方式，

如填写true即按照倒序修复顺序发送，例如
```
SERVER:你好，欢迎来到服务器
SERVER:服务器使用AmazingLobby插件
```

false即按原版顺序由上到下发送
```
SERVER:服务器使用AmazingLobby插件
SERVER:你好，欢迎来到服务器
```

#### enter

是否把一组多行文案**合并成一条**发送。

- `enter: true`：保持原行序，拼成一条消息发送，客户端按换行渲染。
- `enter: false`（默认）：一行发一条，，发送顺序由 `chatfix` 决定。

#### ampm

`ampm` 控制 `{twelvetime}` 在时间**后面**显示什么。例如，同样是服务端时间 15:00：

- `ampm: "上午/下午"`（模板示例）显示 `3:00 下午`；上午 9 点则显示 `9:00 上午`。
- `ampm: "AM/PM"` 显示 `3:00 PM`。
- `ampm: ""` 只显示 `3:00`。

#### join

进服横幅：玩家连接成功时发送，按**房主 / 玩家**拆分。

```yaml
join:
  enabled: true
  # 房主(host)进服时发的文案(包括在线管理host); 房主文案为空时, 房主也沿用下方 player 文案
  host:
    - "[AmazingLobby] 欢迎来到 {serverName}! 当前地图: {map} | 在线: {online}/{max}"
    - "你是房主，使用 .help 查看房主命令！"
  # 玩家(非房主)进服时发的文案
  player:
    - "[AmazingLobby] 欢迎来到 {serverName}!"
```

- 谁是"房主"：框架自带的管理/创建标识（`oneAdmin` 下，首个进服者自动视为房主）。
- 房主文案（`host`）为空时，所有人收到 `player` 文案。
- 进服横幅受 `enter` / `chatfix` 影响。

#### start

开局广播：对局开始（玩家点"开始"）时发给**整房间**。

```yaml
start:
  enabled: true
  lines:
    - "对局已开始！"
    - "当前地图：{map}"
```

#### timecheck

定时器检查间隔，单位**秒**，可选 `1` ~ `180`（默认 `60`，越界或非数字自动回 `60`）。~~双刃剑：数越小，越消耗服务器。数越大，点钟越不准~~

~~报时报时过点了还准什么~~

定时器不是"到点触发"，而是"每隔 `timecheck` 秒看一眼时间"。同一条目每小时/当天只发一次，不会重发。

#### timed

**定点广播**：每天到达各条目 `time` 时，把该条 `message` 广播给整房间。

```yaml
timed:
  enabled: true
  # 24时制; 复制整段自行增删, 条目名字 (test1/...) 在整份文件里不允许重复
  test1:
    time: "8:00"
    message:
      - "早安！新的一天开始了，现在是 {time}"
  test2:
    time: "23:00"
    message:
      - "夜深了，早点休息"
```

#### timeperiod

**进服按时段问候**：每个进服玩家按其**进服时刻**所处时段，收到对应文案一次。

```yaml
timeperiod:
  enabled: true
  night:
    start: "0:00"
    end: "8:00"
    message:
      - "夜深了，记得休息。"
  morning:
    start: "8:00"
    end: "18:00"
    message:
      - "早安，新的一天，愿你万事顺心"
  evening:
    start: "18:00"
    end: "24:00"
    message:
      - "晚上好，享受此刻，愿一切安然"
```

- 每段用 `start`（含）~ `end`（不含）显式写起止，`start: "8:00"` / `end: "12:00"` 即 8:00~11:59。上例中 07:59 进服看到夜间、08:00 起看到上午、18:00 到 23:59 看到晚上。
- `end` 缺省或写 `"24:00"` = 到当天结束；`start` 缺省 = `0:00`；**不支持跨午夜**（`start > end` 的区间视为无效、整段跳过）。
- 区间可重叠，**更晚 `start`（更窄）的那段优先**——适合"全天兜底一段 + 几个窄时段"的写法。
- **旧式只写 `time` 的配置仍兼容**：`time` 当作起点（`start`），区间兜底到当天结束（等价旧版"分界点"语义）；但新写建议用 `start`/`end` 更直观。
- 只在**进服那一刻**发一次，不受 `timecheck` 影响。

#### hourly

**整点报时**：每个整点把 `message` 广播给整房间。

```yaml
hourly:
  enabled: true
  message: "🔔 现在是 {time}/{twelvetime}，整点报时！轻松游戏的同时也要注意休息哦~"
```

每个整点把 `message` 广播给整房间。文案里的 `{time}` / `{twelvetime}` 锚定到整点时刻（如 `03:00` / `3:00 下午`），而非实际触发那一刻。

#### interval

**周期广播**：每 `minutes` 分钟给整房间轮发**一个条目**，具名条目按顺序轮流（发完回第一个）。

```yaml
interval:
  enabled: true
  minutes: "15"
  ad1:
    message:
      - "📢 距离下一次整点报时还有片刻, 记得喝口水~"
  ad2:
    message:
      - "🎮 玩得开心! 有什么建议可以在聊天区留言"
      - "⚠️ 长时间游戏请记得休息, 保护视力"
```

- 具名条目（`ad1` / `ad2` …）按书写顺序轮流：第 1 轮发 `ad1`，第 2 轮发 `ad2`，发完回 `ad1`。条目名字在整个文件里不允许重复。
- 同一轮只发一个条目，不会刷屏。
- `minutes` 可选 `1` ~ `600`（越界/非法回 `15`）。

#### override

**接管服务端内置进服/开局广播**：RW-HPS 服务端本身在 `ConfigServer.json` 里配了两个广播：`enterAd`（进服时发给**单个玩家**的欢迎语）和 `startAd`（开局时发给**整房间**的广播）。这个功能让你把其中某项**交给插件自己的文案段接管**，用两个独立开关控制，不用再去碰服务端自己的配置。

```yaml
override:
  enterAd: true   # 接管进服欢迎: 清空服务端 enterAd, 进服时改由上方 join 段文案
  startAd: false  # 接管开局广播: 清空服务端 startAd, 开局时改由上方 start 段文案
```

- 每个开关独立：`enterAd: true` 只管进服欢迎，`startAd: true` 只管开局广播，可任意组合。
- 开关为 `true` 时，插件在**加载/重载**把服务端对应字段**清空（变成空白不发送）**，那个场景改由插件的 `join` 段（进服）或 `start` 段（开局）来发文案——即"插件优先"。
- 请确保被接管的那条对应插件段（`join` / `start`）文案已写好且未整体关闭，否则该场景将**一条文案都没有**。
- 改写只在**内存里**，插件不回写 `ConfigServer.json`。服务端重启后插件每次启动/`amazinglobby reload` 都会重新接管；若管理员随后在管理端**保存服务端配置**，被清空的值会一并落盘固化。
- 框架硬编码的「玩家: XX 加入服务器」进房提示**不受此功能影响**，无法关闭。

#### 显示方式

进服横幅、进服时段问候等发给**单个玩家**的消息固定走**系统消息区**（整房间广播 `start` / `timed` / `hourly` 同样如此）。

### 占位符

任意文案里可用的动态值：

| 占位符 | 含义 |
|--------|------|
| `{player}` | 进服玩家名（整房间广播无玩家上下文时显示 `-`） |
| `{online}` | 当前在线人数 |
| `{max}` | 最大人数 |
| `{map}` | 当前地图名 |
| `{serverName}` | 服务器名 |
| `{time}` | 当前时间，24 时制 `HH:mm` |
| `{twelvetime}` | 当前时间，12 时制；`ampm` 决定时间后显示的标记，例如 `3:00 下午` |

### 命令参考

**由于本插件极度依赖多条文本窜导致配置时使用命令较为复杂**

**非必要建议不要使用命令编辑而是配置文件**

~~无视风险继续~~：在**服务端控制台**输入 `amazinglobby` 查看帮助。

