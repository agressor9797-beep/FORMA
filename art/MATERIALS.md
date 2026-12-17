# Графика FORMA 1.4

Для 25 прозрачных WebP использована модель [High-poly AK-47](https://opengameart.org/content/high-poly-ak-47) автора Lamoot из OpenGameArt. Лицензия модели [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). Рендеры сделаны для FORMA в Blender 4.3 с Cycles, ортографической камерой, студийным освещением и отдельными материалами для каждого оформления.

Кейс, рисунки для материалов и маска потёртостей созданы с помощью OpenAI ImageGen. Лицензия модели не распространяется на эти изображения.

В каталоге app/src/main/res/drawable-nodpi файл case47.webp содержит кейс. Номера ak0.webp … ak24.webp соответствуют порядку скинов в Game.kt. Режим осмотра показывает исходные рисунки p0.jpg … p24.jpg. Файл scuffs.jpg накладывается во время игры с учётом износа предмета.

## Трёхмерный осмотр в версии 1.5

Файл studio.bin содержит оптимизированную сетку той же модели Lamoot с координатами текстур, нормалями и группами материалов. Каждый блок начинается двумя 32-битными числами в порядке little-endian для количества вершин и индексов. За ними идут вершины по девять 16-битных чисел и 16-битные индексы. Файлы studio_vert.glsl и studio_frag.glsl задают преобразование и освещение для OpenGL ES 2.0.

В Blender создана отдельная сцена с крышкой и двумя замками. В unseal.bin хранятся 40 прозрачных кадра WebP. Перед каждым записана длина в байтах как 32-битное число в порядке big-endian.

## Секретная редкость в версии 1.6

Для «Чёрного солнца» созданы рисунок затмения p25.jpg с помощью OpenAI ImageGen и рендер ak25.webp в Blender. В карточках поверх золотых участков проходит световая волна. При трёхмерном осмотре фрагментный шейдер рассчитывает свечение в координатах модели. Цикл длится 4,2 секунды. Звук eclipse.wav синтезируется скриптом chimes.py.

## Коллекция G22 в версии 1.8

G22 — игровое название. Для рендеров и трёхмерного осмотра адаптирована [модель locarem на OpenGameArt](https://opengameart.org/content/high-poly-glock-18-no-textures) на условиях [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). Сетка с собственной разметкой текстур и группами материалов хранится в studio22.bin.

В Blender подготовлены 15 прозрачных изображений gskin0.webp … gskin14.webp, модель бирюзового кейса case22.webp и 40 кадров раскрытия unseal22.bin. Рисунки gpaint0.jpg … gpaint14.jpg созданы для FORMA с помощью OpenAI ImageGen.

## Коллекция AWP в версии 1.9

Для AWP использована стилизованная игровая модель SniperRifle_1 из [Ultimate Gun Pack от Quaternius](https://opengameart.org/content/low-poly-guns-pack) по лицензии [CC0](https://creativecommons.org/publicdomain/zero/1.0/). В Blender добавлены фаски, материалы и развёртка под 15 рисунков, созданных для FORMA с помощью ImageGen. Рендеры для карточек и модель для интерактивного осмотра используют одну геометрию. Для фиолетового кейса подготовлена отдельная последовательность из 40 кадров.

## Анимация открытия в версии 2.1

Сцены и движение камеры создаёт `art/opening.py` в Blender 4.3 с Cycles и шрифтом DejaVu Sans Bold. Упаковка требует Python и Pillow. Запускайте из корня проекта в Bash. Индексы 0, 1, 2, 3, 4 соответствуют АК-47, G22, AWP, M4A1-S и Desert Eagle.

```bash
for i in 0 1 2 3 4; do
  dir=$(mktemp -d)
  blender -b -t 3 -P art/opening.py -- "$i" "$dir" {0..39}
  python3 art/pack_opening.py "$i" "$dir"
done
```

Звуки защёлок и подъёма крышки синтезирует `art/chimes.py`. Игра запускает их на кадрах 10, 14 и 19 соответственно.

## Коллекция M4A1-S в версии 2.2

M4A1-S — игровое название. В основе стилизованной 3D-модели лежит [M4A1 от 3DModelsCC0, публикация Nisu на OpenGameArt](https://opengameart.org/content/m4a1-assault-rifle) по лицензии [CC0](https://creativecommons.org/publicdomain/zero/1.0/). В Blender подготовлены сглаживание, фаски, развёртка и материалы. Изображения для карточек используют ту же геометрию, что и интерактивный осмотр. 25 текстур для FORMA созданы с помощью ImageGen. Красный кейс и 40 кадров анимации созданы в Blender.

## Материалы и освещение 2.3

Сохраняются лицензии и геометрия моделей из 2.2. Изменены координаты текстур. Новые файлы studio*.bin используют шаг 20 байт. К девяти 16-битным полям добавлены два нормализованных беззнаковых байта с коэффициентом видимости окружающего света и выраженностью открытой кромки. Освещение рассчитано заранее по 160 направлениям для каждой вершины. В игре отражения студийных источников зависят от ракурса и материала.

Графика карточек и маски patina0…3 созданы рендерером из каталога art. Маска износа проецируется в границах изображения предмета. В 3D её источник — scuffs.jpg в локальных координатах модели. Свечение «Чёрного солнца» добавляется движком при показе предмета.

Для пересборки из корня проекта нужны Python 3, numpy, embreex, moderngl, Pillow с WebP и EGL. Исходные двоичные файлы берутся из версии 2.2. Повторно обрабатывать файлы формата 2.3 нельзя.

```bash
src=$(mktemp -d)
for name in studio studio22 studioawp studiom4; do
  git show "1551b38:app/src/main/res/raw/$name.bin" > "$src/$name.bin"
done
python3 art/bake_studio.py "$src" app/src/main/res/raw
python3 art/catalog.py app/src/main/res/drawable-nodpi --masks
python3 art/catalog.py app/src/main/res/drawable-nodpi
```

## Desert Eagle в версии 2.4

Использована игровая модель [Desert Eagle автора SirDraco65 на OpenGameArt](https://opengameart.org/content/desert-eagle-0) по лицензии [CC0](https://creativecommons.org/publicdomain/zero/1.0/). В Blender подготовлены материалы и координаты текстур. Все 20 рисунков созданы для FORMA с помощью ImageGen. Изображения и карту износа можно повторно отрисовать из studiode.bin скриптом catalog.py с флагом --de. У «Пожирателя миров» отдельная фиолетовая анимация в карточке и шейдере.

## Коллекция «Ножи» в версии 2.6

Все пять игровых моделей созданы для FORMA в `edge.py`. Пятнадцать текстур металла и декоративных покрытий создаёт `edge_paint.py`. У бабочки клинок и две рукояти записаны отдельными частями для анимации. Сцена кейса EDGE использует тот же шрифт и студию Blender, что и другие кейсы. Новых сторонних моделей и текстур нет.

Команды из корня проекта для пересборки ресурсов с Python 3, Shapely 2.1+, mapbox-earcut, NumPy, SciPy, Pillow, embreex, moderngl, Blender 4.3 и ImageMagick:

```bash
work=$(mktemp -d)
res=app/src/main/res
python3 art/edge.py "$work/mesh"
python3 art/bake_studio.py "$work/mesh" "$res/raw"
python3 art/edge_paint.py
python3 art/catalog.py "$res/drawable-nodpi" --knives
python3 art/catalog.py "$res/drawable-nodpi" --knives --masks
blender -b -t 3 -P art/opening.py -- 5 "$work" {0..39}
python3 art/pack_opening.py 5 "$work"
convert "$work/casek.png" -trim +repage -quality 96 "$res/drawable-nodpi/casek.webp"
```

## Оперативницы в версии 2.11

Для FORMA с помощью ImageGen созданы восемь оригинальных портретов вымышленных взрослых героинь. Из двух листов по четыре изображения подготовлены отдельные квадратные файлы WebP в `app/src/main/res/drawable-nodpi`. Порядок `agent0.webp` … `agent7.webp` соответствует списку `agents` в Game.kt. При замене сохраняйте порядок, чтобы у игроков не изменились персонажи в инвентаре. Модели кистей и перчаток версий 2.7–2.10 больше не используются.

Кейс отряда создан в Blender. Для сборки кадров из корня проекта в Bash выполните

```sh
mkdir -p /tmp/valkyries
blender -b -t 3 -P art/opening.py -- 6 /tmp/valkyries {0..39}
python3 art/pack_opening.py 6 /tmp/valkyries
```

В игре анимация использует `startagents.webp` и `unsealagents.bin`. Витрина использует отдельный ракурс `caseagents.webp`.

Для осмотра отдельно созданы две оригинальные серии с теми же персонажами в полный рост (ImageGen). В игре это восемь прозрачных текстур `unit0.webp` … `unit7.webp` высотой 1024 пикселя. Центры шеи и пояса для каждого костюма заданы в `stances` в Operative.kt. При замене изображения измерьте эти координаты заново. Движок анимирует рельефную сетку по фронтальному изображению, фиксирует стопы и проецирует результат поворота корпуса и головы на экран. У персонажа нет обратной стороны. Полноценное вращение в 3D доступно только для оружия.
