# 汐匀背单词

一个单文件都不联网的英语单词「快过」小工具。Swing 手绘界面，纯 JDK，没有任何第三方依赖。
配色和字体沿用「汐匀记账」那一套：奶油底、赭红、暖棕。

## 仓库与下载

- GitHub：<https://github.com/xiyunxiyun-coder/WordFlash>
- Gitee：<https://gitee.com/xiyun-coder/WordFlash>

**不想装 Java 就直接下这里**（两边都有，内容一样）：

| 文件 | 大小 | 说明 |
| --- | --- | --- |
| `WordFlash-windows-x64.zip` | 54 MB | 免安装 exe 版，解压后双击 `汐匀背单词.exe`，内置 JRE 和五份词库 |
| `WordFlash-source.zip` | 1.3 MB | 源码包，IDEA 直接打开 |

## 怎么跑

### IDEA（推荐）

1. IDEA 里 `File → Open`，选这个 `WordFlash` 文件夹（不是里面的某个文件）。
2. 右下角等它索引完，JDK 选 21（`File → Project Structure → Project SDK`）。
3. 右上角运行配置里选 **汐匀背单词**，点绿三角。或者直接右键 `src/wordflash/Main.java → Run`。

> 工程文件都配好了：`WordFlash.iml`、`.idea/misc.xml`、`.idea/runConfigurations/汐匀背单词.xml`。
> 如果 IDEA 把 SDK 认成别的版本，改 Project SDK 就行，代码只用到了 JDK 8 就有的 API。

### 命令行

```bash
cd WordFlash
javac -encoding UTF-8 -d out/production (Get-ChildItem -Recurse src -Filter *.java).FullName
java -cp out/production wordflash.Main
```

`已认识的单词数`、`生词本` 都存在程序目录的 `data/` 里，所以**要在 WordFlash 目录下启动**，
不然它会另外建一份空的词库。打成 jar 之后同理，双击运行时工作目录是 jar 所在目录，没问题。

### 打包成 jar

```bash
jar --create --file 汐匀背单词.jar --main-class wordflash.Main -C out/production .
java -jar 汐匀背单词.jar
```

> 打 jar 之前记得把 `res/icon.png` 复制到 `out/production/wordflash/res/`，
> 这样图标跟着 jar 一起走（只拷 jar 到别处也有图标）。

### 打包成 exe（免安装）

`dist/汐匀背单词/` 就是打好的绿色版：里面是 `汐匀背单词.exe`、一个精简过的 JRE、还有 `词库/`。
双击那个 exe 就跑，不用装 Java。重新打一遍：

```bash
jpackage --type app-image --name 汐匀背单词 --app-version 1.0.0 ^
         --input dist/staging --main-jar app.jar --main-class wordflash.Main ^
         --icon res/icon.ico --dest dist
```

- `dist/staging/` 里只放一个 `app.jar`（就是上面那个 jar，改个名），`--input` 指它。
- 打完把 `词库/` 和 `README.md` 拷进 `dist/汐匀背单词/`。
- 要是想再打「带安装向导的单个 exe」，得先装 WiX Toolset 3.x，再用 `--type exe`；现在这台机器没装，所以只做了免安装版。
- 注意：jpackage 要往系统临时目录写东西，在受限沙箱里会报「目标目录不可写」，得用普通权限的命令行跑。

## 词库

`词库/` 文件夹随程序一起发，放了五份现成的：

| 文件 | 词条数 |
| --- | --- |
| 高考3500词大纲.txt | 3508 |
| 四级词汇.txt | 4543 |
| 六级词汇.txt | 3991 |
| 雅思词汇.txt | 5250 |
| 托福词汇.txt | 10318 |

点「导入词库」时，文件选择框会直接停在这个 `词库/` 里（`App.shippedLibrary()` 会先看 jar 旁边、
再看 exe 那一层），挑一个就行。五份一共 27610 条，都验证过没有解析不出来的行。

## 图标

- `res/icon.png`：原图 1220×1220（桌面那张「背」字图）。启动时读进程序，按 16/24/32/48/64/128/256 逐级减半缩出多套尺寸，交给 `setIconImages` 给标题栏和任务栏用。
- 缩小前会先裁到深色外框那一圈（图四周有一圈奶油底，留着小尺寸会糊），裁完再缩放。
- `res/icon.ico`：同样尺寸的 7 帧图标，给桌面快捷方式用。`tools/make_ico.ps1` 可以重新生成：
  ```bash
  powershell -NoProfile -File tools/make_ico.ps1 -Png res/icon-square.png -Ico res/icon.ico
  ```
- 桌面上的「汐匀背单词」快捷方式指向 `javaw.exe -jar 汐匀背单词.jar`，工作目录是本文件夹，图标用 `res/icon.ico`。
  jar 文件自己在资源管理器里还是 Java 图标，那是系统对 .jar 的关联，改不动，除非做 exe。

## 词库格式

UTF-8 的 txt，一行一个词，长这样（`3500.txt` 就是标准样例）：

```
abandon [əˈbændən] v. 抛弃，舍弃，放弃
abstract [ˈæbrstrækt] a. 抽象的 n. 摘要
conduct [kənˈdʌkt] v. 指挥；引导 [ˈkɒndʌkt] n. 行为
apple 苹果
```

- 词后面的 `[...]` 是音标，可以没有；一行里有多个 `[...]` 会按多组「音标 + 词性释义」显示。
- 词性只认 `n. v. a. ad. prep. pron. num. conj. int. vt. vi.` 这几个，认不出的部分整段当释义，不会丢。
- 空行、`#` 开头的注释行会被跳过；同一个词写两遍只留第一条。

## 界面与快捷键

主页：左上角是词库数量，中间两张卡片「全过一遍」「生词本」，右下角「导入词库」。
词库导进来之前两张卡片是灰的，点了没反应；导进来就亮起来。

| 在哪 | 按键 | 作用 |
| --- | --- | --- |
| 主页 | `Enter` | 开始「全过一遍」 |
| 主页 | `Ctrl + I` | 导入词库 |
| 背单词 | `1` / `空格` | 认识 |
| 背单词 | `2` | 不认识 |
| 背单词 | 答完之后**随便按哪个键** | 看下一个（方向键、字母、数字都行）|
| 背单词 | `Esc` | 回主页 |
| 完成页 | 点卡片上的按钮 | 回主页 / 再过一遍 |

键盘统一由 `KeyboardFocusManager` 的 `KeyEventDispatcher` 接，所以不管焦点在哪个控件上、按的是不是字母键，都能收到。
一次按键会先来 `KEY_PRESSED` 再来 `KEY_TYPED`，处理完前者会用 160ms 的时间窗把后者吞掉，免得一按跳两个词。

答「认识」时：边框闪一下黄、左上角分数 +1、旁边飘一个「+1」淡出。
答「不认识」：这个词进生词本，然后再显示音标和意思——先自己想，想完再看答案。

生词本那一遍里答「认识」，词就从生词本移出去；两遍都过完都会回到主页，让用户自己挑下一项。

## 数据文件

```
data/词库.txt     导进来的原始行，一行一个词
data/生词本.txt   还没记住的词，也是原始行
data/来源.txt     上次导入的文件名，主页上显示用
```

删掉整个 `data/` 目录，程序就回到「还没导入词库」的空状态。
写盘用的是「先写 .tmp 再改名」，写到一半断电也不会把词库弄没。

## 代码结构

```
src/wordflash/
  Main.java        入口，开抗锯齿和图片缓存
  App.java         主窗口，主页/背单词页切换，导入、答题后存盘
  Theme.java       配色、字体、贴纸（读 F:\我的画\表情包4）
  Word.java        一行文本 → 单词/音标/词性/释义
  WordFile.java    编码识别（UTF-8/BOM/GB18030）+ 去重
  Store.java       data/ 下三份文本的读写
  Session.java     一遍的题目顺序：按首字母分桶，尽量不挨着同字母
  SelfTest.java    15 项纯逻辑自检，命令行跑 `java -cp out/production wordflash.SelfTest`
  ui/HomeView.java 主页
  ui/StudyView.java 背单词页（闪黄、+1、完成卡片都在这）
  ui/Widgets.java  按钮 / 带键帽的按钮
  ui/Ask.java      自绘的小确认框（导入时问覆盖还是合并）
```

## 一点取舍

- 没有发音、没有例句、没有云端同步，就是「过一遍」这件事本身。
- 乱序是按首字母分桶挑的：每次先挑「跟前一个首字母不同、且剩得最多」的桶，
  实在没得挑（比如词库只剩一个字母）才允许相邻。不是完全随机，但看着不闷。
- 生词本的顺序同样打散，不会每次都是同一个开头。
- 界面贴纸只有主页有，背单词页一个字都不画——按你说的，专心看词。
