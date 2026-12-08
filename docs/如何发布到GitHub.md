# 发版流程

从改版本号到发完 Release 的完整步骤，照做即可。

---

## 一、改版本号

`app/build.gradle` 里两处，**必须同时改**：

```gradle
versionCode 35        // 每次 +1，只能增不能减
versionName "3.1.0"   // 用户看到的版本号
```

版本号怎么定：

| 改了什么 | 版本号 | 例子 |
|---|---|---|
| 修 bug | 第三位 +1 | 3.1.0 → 3.1.1 |
| 加功能（向下兼容） | 第二位 +1，第三位归零 | 3.1.0 → 3.2.0 |
| 不兼容的大改 | 第一位 +1 | 3.1.0 → 4.0.0 |

---

## 二、更新文档

### CHANGELOG.md

在文件顶部加新版本：

```markdown
## v3.2.0（2026-12-XX）

一句话说清这版做了什么。

### 为什么做
...

### 怎么实现
...
```

### 四份 README —— 都要改

`README.md` / `README.en.md` / `README.zh-TW.md` / `README.ja.md`

必须同步的四处：

| 内容 | 在哪 |
|---|---|
| APK 文件名和大小 | 「下载安装」表格 |
| 版本号 | 「下载安装」表格 |
| LUT 数量（210） | 「为什么需要它」 |
| 字符串条数（327 / 127 个占位符） | 「多语言」 |
| 目录条数（213） | 「实现说明」 |

> 漏改英文版的话，外国用户看到的还是旧版本号。

---

## 三、编译

```bash
cd D:\devenv\proj\LumixLutSearch
./gradlew assembleRelease
```

产物：`app/build/outputs/apk/release/app-release.apk`

装到手机上验证一遍再发：

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell dumpsys package io.github.lumixlut.search | grep versionName
```

---

## 四、提交并打标签

```bash
git add -A
git commit -m "feat(v3.2.0): 一句话说明"

git tag -a v3.2.0 -m "v3.2.0 简短说明"
git push origin main
git push origin v3.2.0
```

---

## 五、发 Release 并上传两个 APK

> **这一步是重点。** 每个 Release 要传**两个** APK，文件名不同，内容完全一样。

### 为什么传两份

| 文件名 | 用途 |
|---|---|
| `LumixLutSearch-3.2.0.apk` | 带版本号，存档用，能看出是哪个版本 |
| `LumixLutSearch-latest.apk` | **不带宽本号**，让固定链接永远有效 |

固定链接是这样工作的 —— 它指向「最新 Release 里名字叫 `LumixLutSearch-latest.apk` 的附件」：

```
https://github.com/MangDao/LumixLutSearch/releases/latest/download/LumixLutSearch-latest.apk
```

只要每个版本都传一份这个名字的文件，链接就永远不用改。**换了名字链接就断。**

### 怎么传

**方式一：网页上传**

1. 打开 https://github.com/MangDao/LumixLutSearch/releases/new
2. Choose a tag 选刚推的 `v3.2.0`
3. 标题填 `v3.2.0 简短说明`
4. 说明区把 CHANGELOG 对应段落粘进去
5. 把 `app-release.apk` 拖进附件区，**然后改名为 `LumixLutSearch-3.2.0.apk`**
6. 再拖同一个文件一次，改名为 `LumixLutSearch-latest.apk`
7. 发布

**方式二：命令行**（`gh` 不可用时用 API）

```python
import json, os, urllib.request

T = os.environ["GITHUB_TOKEN"]
RID = 0          # 先建 Release 拿到 id
SRC = "app/build/outputs/apk/release/app-release.apk"
VERSION = "3.2.0"

data = open(SRC, "rb").read()
# 两份都要传，内容同一个文件
for name in (f"LumixLutSearch-{VERSION}.apk", "LumixLutSearch-latest.apk"):
    url = f"https://uploads.github.com/repos/MangDao/LumixLutSearch/releases/{RID}/assets?name={name}"
    req = urllib.request.Request(url, data=data, method="POST",
        headers={"Authorization": f"token {T}",
                 "Content-Type": "application/vnd.android.package-archive",
                 "Content-Length": str(len(data))})
    with urllib.request.urlopen(req) as r:
        d = json.loads(r.read())
    print("OK", d["name"], round(d["size"]/1024/1024, 1), "MB")
```

---

## 六、发完验证

```bash
# 带版本号的链接
curl -sI https://github.com/MangDao/LumixLutSearch/releases/download/v3.2.0/LumixLutSearch-3.2.0.apk | head -1

# 固定链接（重点验这个）
curl -sI https://github.com/MangDao/LumixLutSearch/releases/latest/download/LumixLutSearch-latest.apk | head -1
```

两个都要返回 `200`。

---

## 附：常用链接

| 用途 | 链接 |
|---|---|
| 固定下载（永远最新） | `https://github.com/MangDao/LumixLutSearch/releases/latest/download/LumixLutSearch-latest.apk` |
| Release 列表 | `https://github.com/MangDao/LumixLutSearch/releases` |
| 建新 Release | `https://github.com/MangDao/LumixLutSearch/releases/new` |

---

## 附：踩过的坑

| 坑 | 原因 |
|---|---|
| `gh` 命令不可用 | 这台机器安全策略拦截，改用 `GITHUB_TOKEN` + API |
| 上传报 `FileNotFoundError` | `/tmp` 路径在 Git Bash 下不可见，用项目内相对路径 |
| 固定链接 404 | 忘了传 `LumixLutSearch-latest.apk` 这份 |
| 覆盖安装丢数据 | 签名不一致。本项目一直用 debug 签名，别换正式签名 |
