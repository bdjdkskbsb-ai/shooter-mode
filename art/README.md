# Атлас интерфейса

Готовые файлы уже в src. Для сборки мода рисовать атлас заново не требуется. Векторные примитивы и контурные линии заданы в `art/atlas.py`. Иконки нарисованы для проекта. Текст набран Roboto Condensed, веса 545 и 755. Копия лицензии SIL OFL 1.1 поставляется в META-INF/OFL-RobotoCondensed.txt.

Для правки графики нужны Python 3, Pillow 13.0.0 и fontTools 4.61.1. Скачайте [Roboto Condensed variable](https://raw.githubusercontent.com/google/fonts/main/ofl/robotocondensed/RobotoCondensed%5Bwght%5D.ttf) из google/fonts. SHA-256 `dace262afcee68a5276f200d8026c57221735c0118ab5fda8c2c0d3dc409a8d0`. Запустите `python3 art/atlas.py /path/to/RobotoCondensed.ttf`. Зафиксируйте вместе FieldAtlas.java, field76.png и field76.png.mcmeta. Растеризация зависит от версии FreeType. Для совпадения контрольной суммы релиза используйте готовый PNG из исходников.
