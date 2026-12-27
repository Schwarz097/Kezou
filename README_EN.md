# Kezou

[中文](README.md)

Ever wanted to cast a hexagram with a flick of your fingers? Ever wanted to be a rather unskilled fortune teller?

I'll take care of the complicated, obscure maths for you. Spend your time making sense of the hexagrams instead.

## Features

### Congenital Casting (先天起卦)

*When in doubt, ask the spring breeze; if it stays silent, follow the hexagram.*

Just tap to cast. If you feel like tapping, perhaps this hexagram was destined for you.

### Acquired Casting (后天起卦)

*Tap in secret, and even those who doubt your fortune-telling skills will admire your speed.*

<sub>* If the subject is far away, the Far Away mode automatically locks the lower trigram.</sub>

## About directions

Thanks to my younger sister. We were talking over dinner about my difficulties with divination abroad, and her idea of using an ancient dynastic capital as the reference point for directions gave me a lot to work with.

Speaking of ancient capitals... I chose Luoyang as the origin. A Mercator projection takes care of the angle problem.

<sub>* See [Projection.java](app/src/main/java/com/example/kezou/direction/Projection.java) for details.</sub>

## Installation

Download the APK from Releases. Supports Android 8.0 and later.

## Build

Open the project in Android Studio, sync Gradle and build.

## Data sources

- City data: [GeoNames](https://www.geonames.org/export/) (CC BY; processed into a local SQLite database)
- Hexagram judgments and line statements: *Zhou Yi* (周易)
- English translation: James Legge, *The Yî King* (1882), [transcription source](https://github.com/vedika-io/xalen-ephemeris/blob/fad8890ce7eeff32ab1a060bca8bf8ee89d3f1dd/crates/xalen-iching/src/lib.rs)
- Fonts: subsets of Liu Jian Mao Cao, Ma Shan Zheng and Noto Serif CJK ([SIL Open Font License 1.1 and sources](app/src/main/assets/fonts/))
