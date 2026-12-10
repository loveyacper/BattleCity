# Battle City 1990 设计文档

> 面向想改动这份代码的人：说明整体结构、关键约束（单位、帧率、坐标）、类之间的依赖，以及几个容易踩坑的地方。
>
> 代码位置：`BattleCity1990/src/bert/young/`（原始工程，GBK 编码）；`build-apk/src/`（UTF-8 副本，构建用，两者内容一致）。

## 目录

1. [项目概况](#1-项目概况)
2. [目录结构](#2-目录结构)
3. [运行时结构：Activity / View / 线程](#3-运行时结构activity--view--线程)
4. [类关系图](#4-类关系图)
5. [游戏循环与渲染插帧](#5-游戏循环与渲染插帧)
6. [坐标、格子与单位系统](#6-坐标格子与单位系统)
7. [状态机](#7-状态机)
8. [移动与碰撞](#8-移动与碰撞)
9. [定时器](#9-定时器)
10. [双人对战（蓝牙）](#10-双人对战蓝牙)
11. [UI 与输入](#11-ui-与输入)
12. [资源与精灵表](#12-资源与精灵表)
13. [构建](#13-构建)
14. [已知限制与后续可做](#14-已知限制与后续可做)

---

## 1. 项目概况

Android 版 Battle City（1990）复刻，横屏单机 + 蓝牙双人对战。

| 项 | 值 |
|---|---|
| 包名 | `bert.young` |
| 入口 | `BattleCity`（模式选择）→ `GameActivity`（游戏内） |
| minSdk / targetSdk | 9 / 30（targetSdk 30 是有意选择，见 [§10.4](#104-权限相关)） |
| 屏幕方向 | 强制横屏（`AndroidManifest.xml` 中每个 Activity 都声明） |
| 关卡数 | 35（`res/raw/stage01.tank` … `stage35.tank`） |
| 逻辑帧率 | 18 fps（`GameWorld.FPS`） |
| 渲染帧率 | 60 fps（`GameView.RENDER_FPS`） |

代码风格是 2011 年的 Java：大量静态单例（`Instance()`）、`int` 像素坐标（只有渲染插值和缩放用 `float`）、不依赖现代 AndroidX。

## 2. 目录结构

```
BattleCity1990/            原始工程（Eclipse 时代布局，GBK 源码）
  AndroidManifest.xml
  res/{drawable,layout,menu,raw,values,xml}
  src/bert/young/*.java
build-apk/                 可直接构建的副本（UTF-8 源码，见 §13）
docs/                      本文档
*.png                      截图
```

## 3. 运行时结构：Activity / View / 线程

```mermaid
flowchart LR
    subgraph UI[主线程]
        A[BattleCity<br/>模式/设备列表对话框]
        B[GameActivity<br/>触摸解析]
        C[InfoView.onDraw]
        V[GameView<br/>ScaleImageButton]
    end
    subgraph GT[GameThread 游戏线程]
        L[逻辑帧 18fps<br/>GameWorld.UpdateWorld]
        R[渲染帧 60fps<br/>GameWorld.PaintWorld]
    end
    subgraph NET[蓝牙线程]
        N[NetThread 阻塞读]
        LN[ListenThread / ConnectThread 一次性]
    end

    A -->|startActivity + Intent 参数| B
    B -->|PushAction| Q1[LockFreeQueue 用户指令]
    N -->|PushBluetoothMsg| Q2[LockFreeQueue 网络消息]
    Q1 --> GT
    Q2 --> GT
    GT -->|lockCanvas / unlockCanvasAndPost| V
    A -->|Toast / Handler| UI
    N -->|Handler| UI
```

线程职责：

| 线程 | 做什么 | 入口 |
|---|---|---|
| 主线程 | 对话框、Toast、Activity 生命周期、`InfoView` 绘制 | `BattleCity` / `GameActivity` |
| GameThread | 定时器推进 → 处理输入/网络消息 → 逻辑帧 → 渲染帧 | `GameView.GameThread.run()` |
| NetThread | 阻塞 `read()`、解帧、投递给游戏线程 | `Bluetooth.NetThread.run()` |
| Listen/ConnectThread | 一次性：`accept()` / `connect()`，完成后通过 Handler 回主线程 | `Bluetooth.ListenThread` / `ConnectThread` |

跨线程只走两个 `LockFreeQueue`（`mUserCmd`、`mBluetoothMsg`）和一个 `Handler`；游戏世界 `GameWorld` 只在 GameThread 里被修改。

`InfoView` 是普通 `View`，由主线程 `postInvalidate()` 触发重绘，只读取 `GameWorld` 的少量状态（剩余敌人、生命、分数），不参与逻辑。

## 4. 类关系图

```mermaid
classDiagram
    direction TB

    class Activity
    class SurfaceView
    class View
    class ImageButton

    class BattleCity {
        +GameMode smGameMode
        -Bluetooth mBluetooth
        +onCreate()
        +onCreateDialog(id)
        -_LaunchGame()
    }
    class PrefActivity {
        +getMusic(c) bool
        +getVibrate(c) bool
        +getLife(c) int
        +getStage(c) int
    }
    class GameActivity {
        -Rect mPadRect
        -Rect mFireRect
        -Point mPadCenter
        +onTouch(v, e)
        -GetButtonAt(v, e, idx)
        +SetControlSize(v, size)
    }
    class GameView {
        +Instance() GameView
        +onMeasure(w, h)
        +surfaceCreated()
        +surfaceDestroyed()
    }
    class GameThread {
        +run()
        -ProcessAction()
        -ProcessBluetoothMsg()
        +PushAction(o) bool
        +PushBluetoothMsg(o) bool
    }
    class InfoView {
        +Instance() View
        +onDraw(c)
    }
    class ScaleImageButton {
        -float mScale
        +setPressed(p)
        +onDraw(c)
    }
    class Bluetooth {
        +Instance() Bluetooth
        +Init(handler) bool
        +StartListen()
        +StartConnect(dev)
        +CreateNetThread(sock)
        +StartNetThread()
        +StopNetThread()
        +Cancel()
        +SendMessage(msg)
    }
    class TimerManager {
        +Instance() TimerManager
        +UpdateTimers(now)
        +AddTimer(t)
        +KillTimer(t)
        +KillAll()
    }
    class LockFreeQueue {
        -int mReadPos
        -int mWritePos
        +PushObject(o) bool
        +GetObject() Object
        +PopObject()
    }

    class GameWorld {
        +Instance() GameWorld
        +FPS int
        +STEP int
        +StandardUnit() int
        +Init() bool
        +StartPlay()
        +ShouldUpdate(now) bool
        +UpdateWorld()
        +PaintWorld(c)
        +GetRenderAlpha(now) float
        +HitTest(movable) bool
    }
    class Map {
        +GRID_CNT int
        +Init(sceneWidth)
        +LoadMap(in)
        +GetTerrain(x, y, mask) int
        +ClearTerrain(x, y, mask)
    }
    class GameObject {
        <<abstract>>
        +Pos mPos
        -Pos mPrevPos
        +GetBodyRect() Rect
        +SetPos(x, y)
        +SetMovePos(x, y)
        +SnapshotPos()
        +RenderX() int
        +RenderY() int
        +SetRenderAlpha(a)
    }
    class Movable {
        <<abstract>>
        +Dir mDir
        +Dir mFaceDir
        +int mSpeed
        +UpdateMove()
        #_TryMove(pos) bool
        +HitTest(other) bool
    }
    class Tank {
        <<abstract>>
        +BulletManager mBulletMgr
        +Fire(x, y, dir) bool
        +UpdateBullets()
        +RenderBullets(c)
        +DoMove(dir)
    }
    class PlayerTank {
        +int mScore
        +Init(isClient)
        +Reset(isClient)
        +God(ms)
        +BoostBullet()
    }
    class EnemyTank {
        -TankType mType
        +Init(type)
        +Update()
    }
    class Bullet {
        +BULLET_SPEED int
        +FAST_SPEED int
        +Init(owner)
        +Update()
        +CheckTerrain(pos) bool
    }
    class BulletManager {
        -Bullet[] mBullets
        +CanFire() bool
        +GetBullet() Bullet
        +Update()
        +Render(c)
    }
    class EnemyManager {
        -EnemyTank[] mEnemyTanks
        +Init(stage)
        +CanBornEnemy(loop) bool
        +BornEnemy(loop) EnemyTank
        +Update()
        +Render(c)
    }
    class Bonus {
        +CreateBonus(type) Bonus
        +Update()
        +Paint(c)
    }
    class Headquarters {
        +Init()
        +Update()
        +Paint(c)
    }
    class MyResource {
        +Init(res) bool
        +RawTankSize() int
        +GetSpirit() Bitmap
    }

    Activity <|-- BattleCity
    Activity <|-- GameActivity
    Activity <|-- PrefActivity
    SurfaceView <|-- GameView
    View <|-- InfoView
    ImageButton <|-- ScaleImageButton

    GameObject <|-- Movable
    GameObject <|-- Bonus
    GameObject <|-- Headquarters
    Movable <|-- Tank
    Movable <|-- Bullet
    Tank <|-- PlayerTank
    Tank <|-- EnemyTank

    Tank *-- BulletManager
    BulletManager o-- Bullet
    EnemyManager *-- EnemyTank
    GameWorld *-- Map
    GameWorld *-- Headquarters
    GameWorld *-- EnemyManager
    GameWorld *-- Bonus
    GameWorld o-- PlayerTank
    GameView *-- GameThread
    BattleCity --> Bluetooth
    BattleCity ..> PrefActivity
    GameThread --> GameWorld
    GameThread ..> LockFreeQueue
    Bluetooth ..> LockFreeQueue
    GameWorld ..> TimerManager
    GameWorld ..> Bluetooth
    GameWorld ..> InfoView
    GameWorld ..> MyResource
```

几个要点：

- `GameObject` 只管位置、尺寸、状态、身体矩形；`Movable` 加方向/速度/移动模板方法；`Tank` 加子弹管理和开火。**碰撞用的是逻辑坐标**，绘制用插值坐标（见 §5）。
- `GameWorld` 是唯一的有状态单例，持有 `Map`、两个 `PlayerTank`、`EnemyManager`、`Headquarters`、`Bonus` 以及关卡/阶段状态。
- 子弹不单独管理列表：每辆坦克自带 `BulletManager`（2 发槽位），因此"子弹"归属于发射者，渲染顺序也按坦克来。
- `Bluetooth` 是纯工具单例（socket/线程管理 + 消息序列化），不持有游戏状态；它通过 `GameThread.PushBluetoothMsg()` 把消息送进游戏线程。

## 5. 游戏循环与渲染插帧

`GameView.GameThread.run()` 是一个固定节奏的循环：

```java
while (mRunning) {
    TimerManager.Instance().UpdateTimers(frameStart);
    ProcessAction();          // 用户指令队列
    ProcessBluetoothMsg();    // 网络消息队列
    if (gameWorld.ShouldUpdate(now)) gameWorld.UpdateWorld();   // 逻辑帧（18fps）
    GameObject.SetRenderAlpha(gameWorld.GetRenderAlpha(now));   // 插值系数 0~1
    canvas = mHolder.lockCanvas();
    gameWorld.PaintWorld(canvas);                               // 渲染帧（≤60fps）
    …sleep 到下一渲染帧
}
```

- **逻辑帧**：`ShouldUpdate()` 用 `(now - mStartTime) * FPS > mLoopCnt * 1000` 判断，落后时会连续补帧；一帧内 `mLoopCnt++`。
- **渲染帧**：每帧重新绘制整个场景（`drawColor(BLACK)` + 重画地形/坦克/子弹），并限制到 60fps 避免空转。
- **插帧**：18fps 的逻辑帧之间，物件位移靠插值补出来，否则高速子弹会"一帧一跳"。

插值的实现（`GameObject`）：

| 成员 | 含义 |
|---|---|
| `mPos` | 逻辑坐标，参与碰撞/寻路 |
| `mPrevPos` | 上一逻辑帧的位置，绘制插值基准 |
| `smRenderAlpha` | 全局插值系数，`GameWorld.GetRenderAlpha(now)` 每渲染帧设置 |
| `SetMovePos()` | 连续移动：只改 `mPos`，保留插值基准 |
| `SetPos()` | 瞬移（出生/同步/方向校正）：`mPos` 与 `mPrevPos` 同时对齐，避免"滑过去" |
| `SnapshotPos()` | `UpdateMove()` 开头调用，把当前 `mPos` 记为插值起点 |
| `RenderX()/RenderY()` | 绘制用坐标 = `mPrevPos + (mPos - mPrevPos) * alpha` |

`Paint()` 里一律使用 `RenderX()/RenderY()`；`GetBodyRect()`（用 `mPos`）只给碰撞用。目标渲染帧率写成常量 `GameView.RENDER_FPS`。

## 6. 坐标、格子与单位系统

场景是一个正方形，边长 `sceneWidth`（= `min(view 宽, view 高)` 向下取整到 208 的倍数）。

| 名称 | 定义 | 典型值（sceneWidth = 1040） |
|---|---|---|
| `Map.IMAGE_NUM` | 地图图片数 | 13 |
| `Map.GRID_CNT` | 逻辑格数 = 2 × 13 | 26 |
| `GetImgWidth()` | `sceneWidth / 13` | 80 |
| `GetGridWidth()` | `GetImgWidth() / 2` = `sceneWidth / 26` | 40 |
| `STEP` | `GetGridWidth() / 2` = `sceneWidth / 52` | 20 |
| `StandardUnit()` | `STEP / 4` = `sceneWidth / 208` | 5 |

约束：`sceneWidth` 必须是 `2 * IMAGE_NUM * 8 = 208` 的整数倍，否则 `STEP % 4 != 0`，`MyResource.Assert` 会直接崩。这条约束由 `GameView.onMeasure()` 保证。

尺寸：

| 物件 | `GetBodySize()` |
|---|---|
| 坦克 | `2 * GridWidth`（2 格） |
| 子弹 | `GridWidth / 2` |
| 奖励 / 总部 | `2 * GridWidth` |

速度（每逻辑帧位移）：坦克 `2 * StandardUnit`，敌快速坦克 `3 * StandardUnit`，子弹 `7`，加强子弹 `10 * StandardUnit`。

网络同步用的也是 `StandardUnit` 归一化坐标（`pixel / StandardUnit`），所以两端分辨率不同也能对上同一相对位置。

## 7. 状态机

**整体流程（`GameWorld.GameState`）**

```mermaid
stateDiagram-v2
    [*] --> NONE
    NONE --> BEGINSTAGE: 第一次逻辑帧（挂 1.5s 定时器）
    BEGINSTAGE --> PLAYING: 定时器到点 → StartPlay()（双打要等握手完成）
    PLAYING --> ENDSTAGE: 敌人全灭
    ENDSTAGE --> ENDSTAGING: 立即（同时挂 1.5s 定时器）
    ENDSTAGING --> NONE: 1.5s 后进入下一关 / 回到第 1 关
    PLAYING --> LOSE: 总部被毁或生命耗尽
    LOSE --> [*]: 2.5s 后 finish()
```

**对象状态（`ObjectState`）**

```mermaid
stateDiagram-v2
    [*] --> BORN1
    BORN1 --> BORN2
    BORN2 --> BORN3
    BORN3 --> BORN4
    BORN4 --> NORMAL
    BORN4 --> PROTECT1: 玩家出生后保护
    PROTECT1 --> PROTECT2: 闪烁
    PROTECT2 --> PROTECT1
    PROTECT1 --> NORMAL
    NORMAL --> EXPLODE1: 被击毁
    EXPLODE1 --> EXPLODE2
    EXPLODE2 --> EXPLODE3
    EXPLODE3 --> EXPLODE4
    EXPLODE4 --> EXPLODE5
    EXPLODE5 --> INVALID
```

分类判定的三个静态方法都在 `ObjectState` 上：

- `IsAlive()`：只有 `NORMAL / PROTECT1 / PROTECT2` 参与碰撞和移动；
- `IsGod()`：出生、保护阶段无敌；
- `IsValid()`：需要绘制/参与逻辑（排除 `INVALID` 和 `MINSTATE`）。

## 8. 移动与碰撞

`Movable` 用**模板方法**把"怎么走"和"能不能走"分开：

```java
void UpdateMove() {                 // 固定的移动算法
    SnapshotPos();                  //   记录插值基准
    for (…STEP 分段…) _StepMove(STEP);
    _StepMove(mSpeed % STEP);
}

private boolean _StepMove(int dist) {   // 拆解成单步，便于一格一格检测
    …
    return _TryMove(mTargetPos);        //   抽象，由子类决定是否允许
}
```

- 以 `STEP`（半格）为分段推进，单步失败立即停止，所以撞墙时会停在贴边的位置；
- `Tank._TryMove()`：先做地形检测（铁块/砖块/水/越界都不可通行），再临时 `SetMovePos` 到目标点做动态碰撞，失败则回滚；
- `Tank.HitTest()`：坦克之间允许**轻微重叠**（偏移小于 `STEP` 就算碰撞），避免两车"身体嵌在一起死锁"；
- `Bullet._TryMove()`：地形检测（打砖块时按 `TERRAIN_TYPE_LEFTTOP/…` 四个 1/4 块分别清除，向上/下打会横向溅射）、命中总部则触发爆炸，否则交给 `GameWorld.HitTest()` 处理动态目标；
- 碰撞精度用 `GetBodyRect()`（`mPos`），与绘制用的插值坐标无关。

砖块是 1 格 4 份：`mGridInfo[26][26]` 的每个 `char` 低 3 位是地形类型，高 4 位是四个 1/4 块的掩码。

## 9. 定时器

`TimerManager` 是 Linux 内核风格的**五级时间轮**（来自内核 timer wheel 的思路）：

- `m_list1` 256 个槽、最小刻度 1ms；溢出逐级级联到 `m_list2..5`，覆盖到约 49 天；
- `UpdateTimers(now)` 每次把 `m_thisCheckTime` 推到 `now`，逐毫秒派发 `m_list1` 的槽；
- `Timer(interval, count)` 抽象类：`count = -1` 表示永远重复，`_OnTimer()` 返回 `true` 表示继续，`_OnTimerEnd()` 在结束时调用一次。

游戏里所有延时（出生闪烁、爆炸动画、滑行、保护罩、总部加固、过关延时、GameOver 退出）都挂在这上面，逻辑帧里不需要关心时间。定时器的推进由 GameThread 每轮循环调用，因此精度受渲染节奏限制（≈16ms）。

## 10. 双人对战（蓝牙）

### 10.1 角色与线程

| 角色 | 握手 | 职责 |
|---|---|---|
| SERVER | `listenUsingRfcommWithServiceRecord` + `accept(60s)` | 权威端：生成敌人、判定伤害，把事件广播给客户端 |
| CLIENT | `createRfcommSocketToServiceRecord` + `connect()` | 发送自己的移动/开火；接收敌人状态 |

UUID 固定为 `37812095-2001-0707-8000-617FECBDCAEA`，服务名 `BattleCity`。

### 10.2 帧格式

```
+------------------+----------------+-----------------------+
| 4B payloadLen    | 4B msgType     | payload (payloadLen-4)|
+------------------+----------------+-----------------------+
```

`payloadLen` 含 4 字节类型字段；`NetThread` 先读长度、攒够再解析，粘包/半包由缓冲区 `compact()` 处理。

| 值 | 消息 | 字段 | payloadLen |
|---|---|---|---|
| 1 | `SERVER_READY` | — | 4 |
| 2 | `CLIENT_ACK` | — | 4 |
| 3 | `ENEMY_BORN` | id, x, y, type | 20 |
| 4 | `PLAYER_BORN` | x, y, id, face | 17 |
| 5 | `MOVE` | x, y, id, dir | 17 |
| 6 | `FIRE` | id, x, y, dir | 17 |
| 7 | `BONUS_BORN` | x, y, type | 13 |
| 8 | `ENEMY_HURT` | id, hp | 9 |
| 9 | `HEARBEAT` | 预留，未使用 | — |

坐标都是 `StandardUnit` 归一化后的整数；`dir/face/hp/type` 为 1 字节。

### 10.3 握手时序

```mermaid
sequenceDiagram
    participant S as 服务端 BattleCity
    participant SS as 服务端 GameThread
    participant C as 客户端 BattleCity
    participant CS as 客户端 GameThread

    S->>S: 可被搜索(60s) → StartListen()
    C->>C: 开启蓝牙 → 发现设备 → StartConnect()
    C-->>S: accept() 成功
    S->>S: MSG_ACCEPTED → mode=SERVER → 启动游戏
    C->>C: MSG_CONNECTED → mode=CLIENT → 启动游戏
    SS->>SS: NONE → 1.5s → 玩家出生
    CS->>CS: NONE → 1.5s → 玩家出生
    CS->>SS: PLAYER_BORN
    SS->>CS: SERVER_READY
    CS->>SS: CLIENT_ACK
    CS->>CS: StartPlay()
    SS->>SS: StartPlay()
    loop 游戏中
        CS->>SS: MOVE / FIRE
        SS->>CS: ENEMY_BORN / BONUS_BORN / ENEMY_HURT
    end
```

断线：`NetThread` 读到 `<= 0` 或写失败 → `StopNet()` → 主线程收到 `MSG_DISCONNECT` → Toast + `smGameMode = SINGLE` + `SetPartner(null)`。

### 10.4 权限相关

manifest 只有 `BLUETOOTH` / `BLUETOOTH_ADMIN`，且 `targetSdk = 30`，所以这些接口走"安装时授权"的老路径，没有运行时权限弹窗。**若把 targetSdk 提到 31+**，`listen/connect/getBondedDevices/startDiscovery` 需要 `BLUETOOTH_CONNECT`（搜索还需 `BLUETOOTH_SCAN`）运行时权限，必须补申请逻辑，否则会 `SecurityException`。

应用**不会**主动开关系统蓝牙：只在"创建蓝牙游戏"时请求可发现模式、在"接入蓝牙游戏"时请求开启，二者都是系统弹窗、需用户确认。

## 11. UI 与输入

### 11.1 布局（`res/layout/game.xml`）

```
[ 左侧栏 weight=1 ]  [ GameView 自适应正方形 ]  [ 右侧栏 weight=1 ]
  LOGO (weight=1)                                  InfoView (weight=1)
  方向键 (固定高)                                   开火键 (固定高)
```

- 左右侧栏 `0dp + layout_weight=1` 平分剩余宽度，任何比例都不会把按钮挤出屏幕；
- `GameView.onMeasure()` 自己算尺寸：取可用空间的短边，向下取整到 208 的倍数，然后 `setMeasuredDimension(size, size)`；
- 按键高度在 `GameActivity` 里按屏幕高度设置：方向键 `min(sideWidth, 0.62 * height)`，开火键 `min(0.38 * height, 0.26 * width)`；
- 根布局显式黑底（`#FF000000`），不依赖系统主题（targetSdk 30 拿到的是浅色 window background）。

### 11.2 触摸

- 方向键和开火键共用 `GameActivity` 的 `OnTouchListener`，用 `getGlobalVisibleRect()` 缓存的矩形 + 各自 View 的原点，把事件坐标换算成屏幕坐标再判定（**两个按钮各用各的原点**，否则同时按下会互相踩坐标）；
- 方向键按"主轴谁大算谁"分四个方向，**没有中心死区**；
- `ACTION_UP` 只释放真正抬手的那个键，只有抬方向键才会让坦克停下；`ACTION_CANCEL` 与 `ACTION_UP` 同样处理；
- 按下反馈：`ScaleImageButton` 在 `onDraw` 里用 `canvas.scale` 缩到 88%（60ms 进 / 100ms 回），**不改 View 矩阵**，所以命中区域始终是完整区域。

### 11.3 信息栏（`InfoView`）

面板尺寸完全自适应：`cell = min(宽度/2, 高度/17)`，17 行 = 10 行敌方图标 + 1 行间隔 + 3 行生命图标 + 2 行文字，整块居中。

- 敌方图标：精灵表第 6 列，16×16，按 `cell` 绘制；
- 生命图标：精灵表第 28 列，**只有 8×8**，按 `cell/2` 居中绘制（与敌方图标列对齐）。

## 12. 资源与精灵表

`res/drawable/spirit.png`：624×32，即 **39 列 × 2 行**的 16×16 网格（`RawTankSize() = 高/2 = 16`）。很多图标的实际像素只有 8×8，画在格子左上角，**裁剪时不能按整格切**（例：生命图标 `(28,0)` 的有效区域只有 7×8）。

像素画必须按原始分辨率解码：`MyResource.Init()` 用 `BitmapFactory.Options.inScaled = false`，绘制画布也显式 `setFilterBitmap(false)`（最近邻）。否则 `drawable/`（mdpi）会先被系统按屏幕密度双线性放大 2~3 倍，游戏再从这张"已插值"的图里裁子图缩放到格子大小 → 像素格子对不齐，地形（尤其雪地的斜向条纹）会出现脏边和拼接处的暗线。

第 0 行（`src.top = 0`）：

| 列 | 内容 |
|---|---|
| 0–3 | 玩家坦克（普通 / 快弹 / 双发 / 破铁） |
| 4–11 | 敌方坦克（4 种 × 红/普通） |
| 12–13 | 强化坦克（按血量分档） |
| 14–19 | 奖励图标（6 种） |
| 20–23 | 出生闪烁 4 帧 |
| 24–28 | 杂项小图标；28 列是**生命图标（8×8）** |
| 29–33 | 爆炸 5 帧 |

第 1 行（`src.top = RawTankSize()`）：

| 列 | 内容 |
|---|---|
| 14–20 | 地形图（`14 + terrainType`：NONE/SNOW/GRASS/IRON/BLOCK/WATER/EAGLE） |
| 22–23 | 护罩两帧 |

其它：`bullet.png`（4 方向 × 8px）、`pad.png`（灰度 + 透明通道）、`fire.png`（纯黑底，靠黑色游戏背景融入）、`background.png`（标题画面）、`gameover.png`、`endstage.png`。

音效走 `AudioPool`（`SoundPool`，6 路）：`opening / fire / hit / bonus / blast / gameover / bonus_life`，由 `Misc.PlaySound(AudioID)` 统一入口，受"开启音效"偏好控制。

地图文件 `res/raw/stageNN.tank` 是 13×13 的逗号分隔整数，每个整数按字节拆成 2×2 共 4 个地形，载入后填充 `mGridInfo[26][26]`。

## 13. 构建

原始工程是 Eclipse/Ant 时代的结构（GBK 源码、`Thumbs.db`、`.ico`、大写扩展名资源），现代工具链无法直接构建，因此仓库里放了 `build-apk/`：UTF-8 源码 + 资源副本 + 一个脚本。

```bash
cd build-apk
./build.sh          # 需要 ANDROID_SDK_ROOT 或 ~/Library/Android/sdk
# 输出 BattleCity1990.apk
```

脚本流程：`aapt2 compile` → `aapt2 link`（生成 `R.java`）→ `javac --release 8` → `d8` → `zipalign` → `apksigner`（首次自动生成 `debug.keystore`）。构建产物、APK、keystore 都在 `.gitignore` 里。

**修改源码时两处都要改**：`BattleCity1990/src`（GBK，原始工程）与 `build-apk/src`（UTF-8，实际参与构建），内容除编码外应保持一致。

## 14. 已知限制与后续可做

- **逻辑帧固定 18fps**，没有变步长/追赶上限；设备卡顿时会连续补帧。
- **`SendMessage()` 在游戏线程同步写 socket + flush**，对端阻塞时会拖慢逻辑帧；建议改成写队列 + 独立写线程。
- **没有心跳**（`HEARBEAT` 预留未用），掉线只能靠 `read() <= 0` 或写失败发现。
- **`LockFreeQueue` 是单生产者/单消费者**语义（只有 `volatile` 读写位置），不能当作通用 MPSC 队列使用。
- **`Bonus.mState` 遮蔽了 `GameObject.mState`**，Bonus 的状态机自成一套，改动时注意别混用。
- 双打要求两端从同一关开始（服务端只广播敌人/奖励/伤害，不广播关卡进度）。
- 排行榜/存档没有实现，`PlayerTank.mScore`、生命数只在当局有效。
- `BattleCity` 的模式对话框每次 `showDialog()` 都会重建，标题画面的 `TranslateAnimation` 只在 `onResume` 触发，属历史遗留写法。
