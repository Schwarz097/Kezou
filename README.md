# Kezou

[English](README_EN.md)

很想掐指就能算出一卦？很想当个不熟练的神棍？

复杂晦涩的数学我帮你算好，把时间用来好好解卦就行。

## 功能

### 先天起卦

*遇事不决便问春风，春风不语可随卦象*

按下就起卦哦，想按的时候就是命里有此一卦

### 后天起卦

*偷偷按下，质疑你神棍水平的人都会佩服于你的速度*

<sub>* 相隔两地可以用远在天边模式自动锁定下卦</sub>

## 关于方位

感谢我的妹妹，我在吃饭时和她聊了在国外算命的疑问，她以皇朝古都为中心的方向判别法使我受益颇多。

说起古都...所以我用了洛阳作为坐标原点，墨卡托投影的方式使得角度问题得以解决。

<sub>* 详见 [Projection.java](app/src/main/java/com/example/kezou/direction/Projection.java)</sub>

## 安装

在 Releases 下载 APK 即可，支持 Android 8.0 及以上版本。

## 构建

使用 Android Studio 打开项目，完成 Gradle 同步后即可构建。

## 数据来源

- 城市数据：[GeoNames](https://www.geonames.org/export/)（CC BY，原数据经处理后存入 SQLite）
- 卦辞及爻辞：《周易》
- 英文译文：James Legge, *The Yî King*（1882），[转录来源](https://github.com/vedika-io/xalen-ephemeris/blob/fad8890ce7eeff32ab1a060bca8bf8ee89d3f1dd/crates/xalen-iching/src/lib.rs)
- 字体：Liu Jian Mao Cao、Ma Shan Zheng、Noto Serif CJK 子集（[OFL 1.1 及来源](app/src/main/assets/fonts/)）
