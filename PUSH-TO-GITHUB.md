# 上传到 GitHub 并出 APK

这里没法替你上传（沙箱里 TLS 握手被拦、也没有 git 和你的账号凭证），但整个流程 3 分钟，二选一即可。

---

## 方案 A：网页上传（不用装任何东西，推荐）

### 1. 建一个空仓库

打开 <https://github.com/new>

| 字段 | 填什么 |
|---|---|
| Repository name | `glass-dock` |
| 可见性 | Private / Public 都行 |
| Add a README | **不要勾** |
| Add .gitignore | **不要勾** |
| Choose a license | **不要勾** |

点 **Create repository**。

### 2. 把文件拖上去

新建完成后页面会提示 *"uploading an existing file"*，点它。
也可以直接访问：`https://github.com/<你的用户名>/glass-dock/upload/main`

解压 `GlassDock-source.zip`，**打开解压出来的那个文件夹**，按 `Ctrl+A` 全选里面的所有东西（包括 `.github` 文件夹），拖进网页的上传区域。

> ⚠️ 关键：拖的是文件夹**里面的内容**，不是外层文件夹本身。
> 如果拖了外层文件夹，文件会变成 `glass-dock/app/...`，`.github` 也不在仓库根目录，Actions 就不会出现。

等文件列表出来，确认能看到 `.github`、`app`、`README.md`，然后 **Commit changes**。

### 3. 触发构建

1. 进仓库的 **Actions** 标签页
2. 左侧列表选 **build-apk**
3. 右侧点 **Run workflow** → 绿色 **Run workflow**
4. 约 2 分钟后，点进这次运行，页面最底部 **Artifacts** 里下载 `glass-dock-debug-apk`

### 4. 装到手机

解压得到 `app-debug.apk`，传到手机上安装。

一加需要先开启：**设置 → 关于本机 → 版本信息 → 连点「版本号」7 次** → 返回 **设置 → 系统 → 开发者选项 → 允许安装未知应用**。

---

## 方案 B：命令行（已经装了 Git 的话）

```powershell
cd 解压后的文件夹
git init -b main
git add .
git commit -m "Glass Dock v0.3.0"
git remote add origin https://github.com/<你的用户名>/glass-dock.git
git push -u origin main
```

或者用附带脚本：

```powershell
powershell -ExecutionPolicy Bypass -File .\push.ps1 -RepoUrl https://github.com/<你的用户名>/glass-dock.git
```

首次 push 会弹出浏览器让 GitHub 授权，按提示登录即可。

---

## 常见问题

**Q：Actions 里没有 build-apk**
`.github/workflows/build-apk.yml` 没上传成功。手动补：仓库页 **Add file → Create new file**，文件名填 `.github/workflows/build-apk.yml`，把本地同名文件的内容粘进去，提交。

**Q：构建报 `gradle: command not found`**
是 `gradle/actions/setup-gradle` 那一步失败，把日志贴出来。

**Q：构建报 SDK 相关错误**
`compileSdk = 34` 需要在 runner 上装对应平台，一般 ubuntu-latest 自带。若报错，把 `app/build.gradle.kts` 里 `compileSdk` 改成 runner 已有的版本。

**Q：装机时提示"解析包出错"**
多半是 APK 没下载完整（Artifacts 下载的是 zip，要先解压）。

**Q：想改包名 / 版本号**
改 `app/build.gradle.kts` 里的 `applicationId`、`versionCode`、`versionName`。

**Q：构建额度**
公开仓库免费无限；私有仓库每月 2000 分钟免费额度，这个项目一次构建约 2 分钟。
