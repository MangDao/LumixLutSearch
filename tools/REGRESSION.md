# 本地回归测试

在项目根目录运行 `python tools/check_all.py`。需要 Python 3.10+ 和 JDK 17，将 java、javac 放在 PATH 中。脚本使用临时目录，缓存和重试测试只访问本机回环地址，不访问官方接口。测试需要保持 Python 和 Java 断言启用。

若要验证早期 SQLite，可从 Maven Central 获取 org.xerial 的 sqlite-jdbc 3.21.0.1，保存在项目之外，运行以下命令。

```text
python tools/check_all.py --jdbc ../review/sqlite.jar
```

JDBC 测试在主机上编译项目的 LutSql 和 Store 写入方法，用 JDBC 适配游标和数据库调用。界面测试使用模拟控件、消息队列和线程池，图片加载器测试用 ImageIO 替代 Android 解码器。测试结果不能代替 Android 真机验收。

## 长时间测试

```text
python tools/check_details.py --cycles 18 --delay-ms 800
python tools/check_retry.py --real-time --cycles 12
python tools/check_cache.py --cycles 300 --delay-ms 12000
python tools/check_jdbc.py ../review/sqlite.jar --rounds 2000
```

## Android 验收

1. 全新安装后选“快速开始”。确认目录可查，首次普通刷新不会补齐全部样张。
2. 从数据库版本 6 升级，核对收藏、置顶下载、格调、简介仍在。首次刷新已缓存详情时允许重新识别语言。
3. 开始完整预载，中途取消，再次预载。确认已成功且有原图的同语言记录跳过，未完成项可重试。
4. 快速切换排行和筛选，按作者筛选后重置格调，核对排行保持原题材和作者。用下划线和百分号验证字面匹配。
5. 打开离线缓存后缓存全部样张，取消一次，再完整执行。断网重启并检查已缓存图片的滑动对比。
