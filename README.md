<p align="center">
  <img src="docs/images/logo.png" width="88" alt="轻言输入法 Logo">
</p>

<h1 align="center">轻言输入法 · Qingyan</h1>

<p align="center">
  <strong>中文打字，跨语言聊天。想说就说，想离线也行。</strong>
</p>

<p align="center">
  <a href="https://github.com/luoxiao42/qingyan-input-method-android/releases/tag/v0.3.8-preview">0.3.8 预览版</a> ·
  <a href="#语音输入">听写怎么选</a> ·
  <a href="GUIDE.md">使用手册</a> ·
  <a href="AGENTS.md">让 AI 帮你改</a> ·
  <a href="docs/hello.md">为什么重写</a> ·
  <a href="ROADMAP.md">更新计划</a>
</p>

在 X 上回一条日文评论，点「文A」，用中文写草稿。稍停一下，日文就会填进当前输入框，检查后再发送。也可以长按空格说一段中英夹杂的话，让轻言帮你补好标点、理顺长句。

**0.3.8 把功夫花在了每天要敲上千次的键盘上。**

- **九键更懂上下文。** 「明天早上」后面打 `22694`，你可能想要「包子」。打开万象和 4M，轻言会参考前面几个字，给搭得上的整词留住首选。你常点的搭配也有机会回到第一屏。
- **全拼手滑两次也能救。** 一串拼音切不开时，轻言会尝试修正连续或隔开的两次邻键误触。先显示候选，后台结果赶不上就按你看到的上屏。
- **翻译可以有自己的口吻。** 给日语聊天和墨西哥西班牙语选好语气，或自己写提示词。想进一步改键盘，可以把[开发说明](AGENTS.md)交给你的 AI。

九键专项实测中，90 道有上文的同码题，双模型有 **89 道在前五找到目标词，65 道首选命中**。[测试条件、单模型对比与延迟](docs/spoken.md#九键实测)

## 下载与安装

**Android 8.0 及以上，ARM64。两版选一个即可。** 安装后可直接用全拼、九键、英文补全和本机学习，无需账号或 API Key。

| 下载 0.3.8 | 适合谁 |
| --- | --- |
| [**完整版 APK**](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.8-preview/qingyan-qwen-arm64-preview.apk) | 想用 Qwen 在手机上听写中英混说的长句。包含轻量版的全部功能，另带 Qwen 推理引擎。 |
| [**轻量版 APK**](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.8-preview/qingyan-arm64-preview.apk) | 日常打字、翻译、云端听写或使用 Paraformer。也能完全离线听写。 |

两版使用相同包名和签名，可以相互覆盖安装。语音模型按需下载，**只打字不用下载模型**。0.3.8 发布包均内置大词典 v15，共 163,886 条词语与读音记录。旧版已启用的外部词典会继续优先使用。想换成 v15，在「词典与增强」点「恢复内置词典」。如果是自己的词典，请先保留原文件。

1. 打开轻言，点「去系统设置开启」，在系统列表打开轻言的开关。
2. 回到轻言，点「选择轻言输入法」。首页可切全拼或九键，试打 `nihao` 或 `64426`。想调震动、换皮肤、删掉学错的词，在右上角点「找设置」。

[本版更新与校验方法](docs/release.md) · [配套源码和 SHA-256 清单](https://github.com/luoxiao42/qingyan-input-method-android/releases/tag/v0.3.8-preview)

## 语音输入

在首页点「语音输入」。想边说边看文字，选实时听写。经常口述长消息、夹杂英文，推荐智能整理。希望录音和文字都留在手机，选完全离线。

| 方式 | 从说话到上屏 | 需要准备 |
| --- | --- | --- |
| **实时听写** | 录音和已配置的热词发给语音服务，识别结果实时显示。需要语音直译时选这档 | [腾讯混元 Hy-ASR](https://cloud.tencent.com/document/product/1093/48982) 或 [豆包 Seed-ASR](https://www.volcengine.com/docs/6561/1354869) 的凭据 |
| **智能整理** | Paraformer 在手机上识别并预览。松手后按需把原稿和整理热词交给大模型，补标点、断句、整理数字和英文，再一次上屏。录音留在手机 | 两版都支持。[Paraformer INT8](https://huggingface.co/csukuangfj/sherpa-onnx-paraformer-zh-2023-09-14/tree/def027084691107096b5ebba69785756d63de6c5) 约 232 MiB，推荐填 [DeepSeek Key](https://platform.deepseek.com/api_keys)，也可选 [Gemini](https://ai.google.dev/gemini-api/docs/api-key)、[OpenAI](https://platform.openai.com/api-keys) 或兼容接口 |
| **完全离线** | 手机本地预览和定稿。模型装好后可断网听写，无需密钥，失败也不会转到云端 | 完整版在兼容设备上可选 [Qwen3-ASR 0.6B](https://huggingface.co/Qwen/Qwen3-ASR-0.6B)。轻量版或不支持 Qwen 的设备可直接用 Paraformer 原稿 |

**中英混说怎么调？** 在「智能整理 → 整理偏好与热词」填常用人名和英文产品名。Paraformer 可在本机优先识别中文热词。选 DeepSeek 时，最多 6 组英文备选随文字一起发送，供模型核对拼写。前文默认不发送。说到变量名或拼读的字母时，轻言会尽量保留原词，让句子其他部分照常整理。[热词、数据发送与原稿恢复](GUIDE.md#语音输入的三种方式)

<p align="center">
  <img src="docs/images/settings-home.png" width="30%" alt="首页试打区、全拼和九键切换、找设置">
  <img src="docs/images/voice-modes.png" width="30%" alt="实时听写、智能整理、完全离线三种方式">
  <img src="docs/images/qwen-mirrors.png" width="30%" alt="Qwen 原站、两条备用线路和本地导入">
</p>

- **说一句**，没有待选拼音时按住空格，震动后开始说，松手结束，上滑松手取消。默认「按下即预录」会提前开启麦克风，短按、滑动移光标时丢弃预录，不上传。可在「按键手感」关闭。
- **说一长段**，从键盘切换菜单打开语音面板，点一下开始，再点一下停止。最长 60 秒。智能整理时可点「用原稿」，整理失败也会保留原稿。光标前文辅助整理默认关闭。
- **下载 Qwen** 需要 Android 9 及以上和支持 FP16、dotprod 等指令的处理器。完整版只内置引擎。在「完全离线」点「下载并启用离线听写」，获取约 803 MiB 的 Q8 模型，手机校验后将词表和对应权重精简至约 719 MiB。支持 Hugging Face、Sufy 和 HF Mirror，失败自动换线路。也可[下载指定原件并本地导入](offline-asr/qwen/README.md#备用下载)。连续听写可能增加耗电和发热。

## 文A 翻译与回复

- **草稿翻译**　点「文A」，选目标语言，用中文打字。默认停顿约 1.2 秒后翻译。可选英语、日语、西班牙语（墨西哥）、韩语、葡萄牙语、法语、德语和简体中文。语音直译需另配实时听写。
- **接着聊**　复制对方的消息，点左侧文字直接粘贴，点右侧「AI 怎么回」才发送消息生成三种回复。也可选中文字，再点润色、精简或翻译。
- **定制语气**　翻译与语音整理可以使用不同模型。可选内置风格，或写一段自己的提示词，比如回朋友的帖子时试试下面这句。

> 保留我的吐槽，别替我解释笑点，也别替我加感叹号。

## 日常打字与隐私

<p align="center">
  <img src="docs/images/voice.png" width="31%" alt="长按空格开始听写，上滑取消">
  <img src="docs/images/mixed.png" width="31%" alt="中文模式输入 claudemoxing，候选显示 Claude模型">
  <img src="docs/images/keyboard.png" width="31%" alt="全拼键盘和试打区">
</p>

- **打字**　全拼支持邻键纠错和中英混输，九键左栏可逐音节选音。上滑逗号输句号，横滑空格移光标。英文拼写建议点选才替换，输入 thank 和空格后可以接 you。万象和 4M 神经重排按需安装。
- **学习**　逐字点选拼出的 2～4 字新词，拼一次就能记住。长按候选可置顶或忘记，也能到「学习与隐私」批量删除。普通打字和个人学习在本机完成。
- **定制**　可改主题、工具栏、按键手感和翻译提示词。支持用一句话生成配色和快捷短语，或导出配置交给 [AI Agent](AGENTS.md) 修改。
- **隐私**　剪贴板历史默认关闭。验证码提示默认开启，只在普通输入框中检查最近 60 秒内的非敏感剪贴板。公开安装包不含服务密钥，覆盖安装通常会保留手机上原有的配置。详见[数据使用与清除](GUIDE.md#隐私与许可)。

九键和全拼的回放结果、测试条件与局限见[打字实测](docs/typing-review.md)。

## 需要哪些 API？怎么选？

**打字和离线中文听写，零个。** 全拼、九键、英文、个人学习和本地联想都能离线用。下载万象和 4M 需要联网，不用填 API Key。需要配置服务时，点「如何获取密钥？」查看对应平台的说明。

- **想使用云端听写**，在首页「语音输入」选一家语音识别服务。中文聊天我推荐先试腾讯混元，已有火山引擎账号可以试豆包。
- **只想翻译、润色或让 AI 帮忙回复**，在「文A 翻译」配一个大模型就够了。多语言聊天我推荐先试 Gemini Flash，中文改写可以试 DeepSeek Flash。自定义皮肤也复用这份配置。
- **想说中文直接出外语**，两类各选一家。比如腾讯负责听写，Gemini 负责翻译。智能整理档只生成听写稿。

| 在轻言里选 | 开通或查看接口 | 需要填写 |
| --- | --- | --- |
| 腾讯混元 · 实时 | [腾讯云实时语音识别](https://cloud.tencent.com/document/product/1093/48982) | AppID、SecretId、SecretKey。默认引擎 `Hy-ASR` |
| 豆包 Seed-ASR · 实时 | [火山引擎语音识别](https://www.volcengine.com/docs/6561/1354869) | 新版填 API Key。资源 ID 有默认值，旧版在「接口与模型」补 App Key 并用 Access Key 鉴权 |
| Whisper 兼容 · 停止后识别 | [音频转写接口](https://platform.openai.com/docs/guides/speech-to-text) | API Key、HTTPS 基础地址、转写模型。服务须支持 `/audio/transcriptions` |
| Gemini | [Google AI Studio](https://ai.google.dev/gemini-api/docs/api-key) | Gemini API Key，选择账号可用的 Flash 模型 |
| DeepSeek | [DeepSeek 开放平台](https://platform.deepseek.com/api_keys) | API Key，默认 `deepseek-flash`（[模型列表](https://api-docs.deepseek.com/quick_start/pricing/)） |
| OpenAI 兼容 | 已有的聊天模型服务 | API Key、HTTPS 基础地址、模型名。服务须支持 `/chat/completions` |

展开「接口与模型」可以修改模型或资源 ID。兼容接口填到基础路径即可，例如 `https://api.openai.com/v1`，轻言会自动补上操作路径。

腾讯默认开启「整句复识」，符合条件的录音会在实时识别之外再提交一次，可能单独计费。只想用实时识别，可以在「实时听写 → 听写偏好与热词」里关掉。各服务独立计费，遇到欠费或额度不足，先检查对应平台的 API 余额和权限。

## 构建与 AI Agent 定制

纯 Java + C++17，直接用 Android SDK、NDK 和 Python 标准库构建。想改主题、手势、词表或提示词默认值，把仓库和 [AGENTS.md](AGENTS.md) 交给你喜欢的 AI。

```sh
python3 tools/build.py test
python3 tools/build.py apk
```

上面生成轻量版。带 Qwen 引擎的三档完整版请按 [Qwen 构建说明](offline-asr/qwen/README.md) 准备引擎，再执行 `python3 tools/build.py release`。

[构建环境与校验](GUIDE.md#构建与验证) · [解码引擎](engine) · [Android 端](app/src/main/java/org/qingyan/ink) · [解码设计记录](RIME-BOUNDARIES.md)

## 许可

轻言原创代码与文档采用 [MIT + NO CLAUDE（MITNC-1.0）](LICENSE)（带有特定主体排除条款的源码可用许可，不符合 OSI 开源定义。独立用户为自己的目的选择工具见第 2(c) 条）。词典数据与第三方材料保留各自许可，详见 [NOTICE.md](NOTICE.md)、[中文词表来源](data/licenses/SOURCES.txt)与[英文词表来源](data/licenses/EN_SOURCES.txt)。
