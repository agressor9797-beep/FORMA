# Материалы FORMA 1.2

Снимки поверхностей взяты из [Poly Haven](https://polyhaven.com/license) на условиях [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). Файлы finishXY.jpg в app/src/main/res/drawable-nodpi используются как текстуры для Blender и для режима «Рисунок». X — номер коллекции от 0 до 6, Y — номер редкости от 0 до 5. В art/surfaces хранятся ещё две карты для материала основы.

| Файл | Страница ресурса | Карта |
|---|---|---|
| finish00.jpg | [old_sandstone_02](https://polyhaven.com/a/old_sandstone_02) | Diffuse 1K |
| finish01.jpg | [brown_leather](https://polyhaven.com/a/brown_leather) | Diffuse 1K |
| finish10.jpg | [blue_metal_plate](https://polyhaven.com/a/blue_metal_plate) | Diffuse 1K |
| finish11.jpg | [denim_fabric](https://polyhaven.com/a/denim_fabric) | Diffuse 1K |
| finish20.jpg | [lichen_rock](https://polyhaven.com/a/lichen_rock) | Diffuse 1K |
| finish21.jpg | [green_metal_rust](https://polyhaven.com/a/green_metal_rust) | Diffuse 1K |
| finish30.jpg | [dark_rock](https://polyhaven.com/a/dark_rock) | Diffuse 1K |
| finish31.jpg | [rust_coarse_01](https://polyhaven.com/a/rust_coarse_01) | Diffuse 1K |
| finish40.jpg | [dark_wood](https://polyhaven.com/a/dark_wood) | Diffuse 1K |
| finish41.jpg | [quatrefoil_jacquard_fabric](https://polyhaven.com/a/quatrefoil_jacquard_fabric) | Diffuse 1K |
| finish50.jpg | [marble_01](https://polyhaven.com/a/marble_01) | Diffuse 1K |
| finish51.jpg | [leather_white](https://polyhaven.com/a/leather_white) | Diffuse 1K |
| finish60.jpg | [leather_red_02](https://polyhaven.com/a/leather_red_02) | coll1 1K |
| finish61.jpg | [lacquered_cherry_wood](https://polyhaven.com/a/lacquered_cherry_wood) | Diffuse 1K |
| metal.jpg | [metal_plate](https://polyhaven.com/a/metal_plate) | Diffuse 1K |
| wear.jpg | [rusty_painted_metal](https://polyhaven.com/a/rusty_painted_metal) | Diffuse 1K |

Оформления для редкостей 2–5 и маска царапин scuffs.jpg созданы для FORMA с помощью OpenAI ImageGen. Лицензия CC0 выше относится только к перечисленным в таблице фотофактурам.

Для рендера используйте из корня проекта `blender -b -P art/tokens.py` в Blender 4.3. Скрипт использует прежние модели и новую проекцию текстур, сохраняет 42 прозрачных WebP размером 1260 × 560. Износ накладывается при показе предмета в игре.
