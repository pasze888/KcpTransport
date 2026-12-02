# KcpTransport 的目标

这份文件回答「这个模组为什么存在、什么算做完、什么永远不做」。**决策理由**在 `docs/adr/`，**词汇**在 `GLOSSARY.md`，**用法**在 `README.md`；这里只写目标本身。

## 一句话

给 Minecraft 的连接**加一路可选的** KCP(UDP) 承载，让弱网下的连接比原版 TCP 更稳；不参与的人完全不受影响。

## 收益假设

**核心假设：丢包与抖动下，KCP 比 TCP 的卡顿更少。** 这是整个项目存在的理由。

| 项 | 状态 |
|---|---|
| 手段已验证（连接真的跑在 UDP 上） | ✅ [#18](docs/verification/issue-18-kcp-prefix-join.md) 实机进服 |
| 目的已验证（弱网下比 TCP 好） | ❌ **没有任何实测** |

全仓没有一条 `tc netem` 对照数据，`docs/verification/` 里也没有延迟或丢包数字。**当前只能主张「换了一条承载」，不能主张「更快更稳」。**

这个假设一旦被证伪（例如弱网下 KCP 反而更差），项目的理由就消失，应当记录并停手——而不是靠调参维持叙事。

## 硬约束

这些不是权衡项。破坏任何一条都意味着做错了方向。

| 约束 | 含义 | 出处 |
|---|---|---|
| **双栈并存** | 同一端口号上 TCP 与 UDP 同时监听；原版 TCP 监听一行未改 | [ADR-0005](docs/adr/0005-dual-stack-not-pure-kcp.md) |
| **opt-in** | 只有地址里写了 `kcp;` 前缀才走 UDP；其余一切走 TCP | [ADR-0003](docs/adr/0003-address-prefix-opt-in.md) |
| **零影响** | 未装模组的玩家、Realms、服务器转送、列表 ping 全部照原版 | [ADR-0003](docs/adr/0003-address-prefix-opt-in.md)、[ADR-0005](docs/adr/0005-dual-stack-not-pure-kcp.md) |
| **原版管道不改** | 分帧、压缩、加密、包编解码、`Connection` 逐字节复用；只换最底下的字节流通道 | [ADR-0002](docs/adr/0002-no-adapter-layer.md) |
| **快速失败** | 写了前缀但对端没监听 = 连接失败，不回退 TCP | [ADR-0003](docs/adr/0003-address-prefix-opt-in.md) |
| **不拖垮服务** | UDP 绑定失败只记一条 warn，TCP 照常服务 | `KcpServerListener.start` |
| **静默关闭** | 坏包丢弃而不是终结会话；不刷异常栈 | `Ukcp#input`、`THIRD-PARTY-NOTICES.md` |

## 明确不做

每一条都是决策，不是待办。

- **纯 KCP / 关掉 TCP**。会砍掉 vanilla 客户端、代理、列表 ping、Realms 与转送（ADR-0005）。
- **自动协商**（握手公告、盲探测、探测超时、回退 TCP）。前缀就是开关；探测要付满超时，还向每台服务器发垃圾 UDP 包（ADR-0003）。
- **每主机的能力记忆**（持久化或内存缓存）。键对不上会静默失效。
- **FEC / 纠删码 / 多流优先级**。线上格式保持标准 24 字节头，不上私有扩展。
- **面向玩家的配置界面 / 配置文件 / 总开关**。调参走系统属性。
- **超大包的按尺寸切分或丢弃策略**。超限即拒绝并关连接，这是如实的行为。
- **给内嵌层做门面封装**。5,700 余行 vendored 代码不套抽象。
- **列表 ping 走 KCP**。列表里显示的延迟是 TCP 的，这是接受的取舍。

## 维护边界

内嵌了 java-kcp 的内核与会话层（Apache-2.0）和 kcp-netty 的通道外壳（MIT）。分叉纪律：

- **只为「在 MC 自带的 Netty 上正确运行」而分叉**，不做功能增强。每处分叉打 `// KcpTransport:` marker，散文进 `THIRD-PARTY-NOTICES.md`。
- **处数不在文档里写死**，以 `grep -rn "KcpTransport:" src/` 为准。
- **上游的行为缺陷优先修在读取点**（如 #23 的零长 PUSH null 守卫），而不是重写上游逻辑。
- **重新内嵌时按 marker 与 `THIRD-PARTY-NOTICES.md` 逐条对账**。

## 现在到哪了

| 项 | 值 |
|---|---|
| 目标版本 | MC 26.3 / NeoForge 26.3.0.90 / JDK 25 |
| 版本号 | `0.1.0`，未发布，无 tag |
| 冒烟 | 9 个，全挂 `check`：`smokeKcp`、`smokeAddressPrefix`、`smokeClientConnection`、`smokeConcurrency`、`smokeHandshake`、`smokeFailureSemantics`、`smokeKernel`、`smokeRebind`、`smokePolicy` |
| 单帧上限 | 255 段 / 350,880 字节，每次构建实测边界 |
| 窗口 | 服务端 32/128，客户端 1024/1024 |
| 会话 loop | 固定 2 条（未按负载定参） |
| 决策记录 | ADR 0001–0009 |

## 已知缺口

按对玩家的影响排序。

1. **弱网收益未验证**（见上）。这是目标层缺口，不是实现缺陷。
2. **服务端不回收静默会话**：内核不查死链，且服务端子管道不发 `channelReadComplete`，读超时在第一条应用消息后即失效。实测与修法见 `THIRD-PARTY-NOTICES.md`。
3. **换网络必然掉线重连**：会话只按远端地址索引，NAT 重绑定不被吸收（ADR-0009，主动回退）。
4. **无发布链路**：只有 `build.yml`，没有 release 工作流，也没有 `CHANGELOG.md`。
5. **会话 loop 数未定参**：固定 2 条，`KcpServerListener` 里留着待实测的注释。

## 怎么算成功

按顺序，前一条不成立后一条无意义：

1. **不伤害**：vanilla 玩家、Realms、转送、列表 ping 的行为与未装模组逐项一致（已有冒烟守着）。
2. **真在 UDP 上**：带前缀的连接确实走 KCP（#18 已证）。
3. **弱网更好**：`tc netem` 注入丢包与抖动，同一条会话路径下 KCP 的卡顿与重传停顿显著低于 TCP。**待测。**
4. **可发布**：release 工作流、变更日志、版本标签齐备。

第 3 条是唯一还没动过的，也是最该先做的一条——它决定这个项目值不值得继续。
