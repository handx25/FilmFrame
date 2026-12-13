# FilmFrame Windows 字体

沿用 Android v1.8.1 的开源字体：

- 中文：Noto Sans SC，常规 400 / 半粗 600。
- 英文、数字、西文标点：Inter，常规 400 / 半粗 600。

字体派生名为 FilmFrame UI SC / FilmFrame UI Latin。不是苹方或 SF Pro，未打包 Apple 字体。

字体文件已经子集化，中文覆盖 GB2312 常用字符及应用使用字符，其他字符由 Windows 字体回退补充。字体内嵌于 EXE，启动时写入 `%LOCALAPPDATA%\FilmFrame\fonts-1.8.1`，不向系统安装字体。设置及导出处理均不需要联网。

字体仍按 SIL Open Font License 1.1 分发，完整版权及许可位于 `assets\Inter-OFL.txt` 和 `assets\NotoSansSC-OFL.txt`，也内嵌于 EXE。

来源：

- https://github.com/google/fonts/tree/main/ofl/notosanssc
- https://github.com/google/fonts/tree/main/ofl/inter
