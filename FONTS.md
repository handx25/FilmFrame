# FilmFrame 1.10.14 字体说明

安卓系统不自带苹方或 SF Pro。本版本没有打包这两款 Apple 字体，也不将替代字体宣称为苹方或 SF Pro。SF 字体公开许可不允许嵌入非 Apple 平台软件，见 https://developer.apple.com/fonts/ 。若后续有单独允许嵌入安卓并分发的字体授权，可以再作替换。

本版本实际使用以下开源字体，依据 SIL Open Font License 1.1 随应用分发：

- 中文：Noto Sans SC（思源黑体系列），400 与 600 两种真实字重。来源：https://github.com/google/fonts/tree/main/ofl/notosanssc 。
- 英文、数字及西文标点：Inter，400 与 600 两种真实字重。来源：https://github.com/google/fonts/tree/main/ofl/inter 。

字体通过 Google Fonts CSS API 获取静态 TTF，并作字符子集化和派生字体重命名。中文包含 GB2312 常用字符及本应用源码中用到的字符；英文包含基本拉丁与扩展拉丁、常用标点。缺少的罕见字符使用安卓字体回退。

派生字体名为 FilmFrame UI SC 与 FilmFrame UI Latin。原始版权声明和 OFL 全文位于 `assets/fonts/NotoSansSC-OFL.txt` 与 `assets/fonts/Inter-OFL.txt`，也随 APK 打包。它们仍依 OFL 分发。

`tools/prepare-fonts.py` 使用 fonttools 生成同名子集，输入目录须提供对应静态源字体和许可证。一般构建直接使用已提供的子集，不需要下载字体或安装 fonttools。

界面中中文与西文按文字段分别应用字体，动态百分比、照片数量、导航文字、按钮和结果卡片均使用同样的逻辑。自绘的中文提示使用相同中文字体；导出照片不叠加任何界面字体。
