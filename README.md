# Principia Weather

Minecraft Java 1.21.1 / NeoForge 21.1.268。Core が必須。Artisans、Cultivation、Vitalis、Disaster は不要。

## 計器と暦の使い方

0.1.2-dev では次の3点を作れる。材料の並べ方は自由で、どれも持ち物画面の2×2枠で作成できる。手に持って空中を右クリックすると、結果がホットバーの上に表示される。クリエイティブでは「道具と実用品」から選べる。

| 道具 | 材料（各1個） | 表示 |
|---|---|---|
| 温湿度計 | ガラス瓶、レッドストーンダスト、銅インゴット | 外気温（°C）と相対湿度（%） |
| 風向風速計 | 羽根、糸、棒、銅インゴット | 風が吹いてくる方角（8方位）と水平風速（m/s） |
| 暦 | 紙、イカスミ、糸 | 地上世界の年、季節、季節内の日付 |

風が南へ進むときは「北の風」と表示する。風速表示は小数第2位以下を切り捨て、0.1 m/s 未満は「ほぼ無風」とする。計器は使用時に現在地の地域気象を読み取る。建物や風車の風上の壁による遮蔽は含まない。通常世界以外では外気の測定ができず、暦は全次元で読める。アイコンはバニラの画像を仮使用している。

## 地域気象の取得

サーバースレッドで `WeatherMod.sample(level,pos)` を呼ぶ。通常世界の読み込み済み地点では Core の Atmosphere を返す。境界外、未ロード、他次元は空。気温 K、気圧 Pa、相対湿度 0〜1、東・上・南の風速 m/s。風は流れる向き。密度 kg/m³ は必要時のみ求める。

32 m 格子で移動する二つの気圧場と勾配から地域風を近似する。200 tick ごとの値を時空間補間し、次元ごとに直近 1024 点まで保持する。睡眠で昼夜補正は変わるが、風は経過 tick 基準。参照時だけ計算し、周辺チャンクや不在期間をシミュレートしない。

気温と湿度はバイオーム・昼夜・降水の簡易推定。気圧と気温は標高で補正する。屋内判定、建物による風、上昇気流、天候の変更、プレイヤーへの不利益は含まない。

## 暦と季節

サーバースレッドから `WeatherMod.calendar(level)` を呼ぶと、全次元で共有する地上世界の暦を取得できる。地上世界を取得できない場合は空を返す。地点の指定やチャンクの読み込みは不要。

- 導入時は春の1日目。春夏秋冬は各24日で、1年は96日。年・年内の日・季節内の日は1から数える。既存ワールドの経過日数は遡って加算しない。
- 地上世界の通常の夜明けと睡眠で迎えた朝に1日進む。日の境界はバニラの時刻0。時刻の停止中は暦も停止する。各 tick の開始と終了だけを比較して、時刻コマンドによる飛びや巻き戻しを除外する。進んだ日数はワールドに保存する。
- `WorldCalendar.at(gameTime, dayTime, elapsedDays)` は経過 tick、昼夜の時刻、保存した日数から表示用の値を得る。季節による気温・作物・設備への補正、設定画面、暦変更コマンドは未実装。

## 開発

Java 21 で `./gradlew clean check weatherSources` を実行する。ここで作る ZIP は連携用ソース。ゲーム用 JAR と GameTest は [Core](https://github.com/xpotato-mc/principia-core) 側で `./gradlew -PweatherDir=../principia-weather :weather:build :neoforge:runGameTestServer` を実行する。通常の Core ビルドはハッシュ固定版を使用する。

## Wind flight (0.1.4-dev, NeoForge 1.21.1)

Weather samples the Overworld grid on the server and applies only the change in horizontal drag relative to still air. Horizontal velocity changes are capped at 0.012 blocks/tick per tick. A solid upwind block or missing chunk in the six-block probe suppresses the effect. This local approximation does not simulate ventilation. Living entities, water, lava, grounded and stationary entities are excluded.

Entity type tags under `data/principia_weather/tags/entity_type/` select the response in priority order.

| Tag | Default |
|---|---|
| wind_bullet | Empty. Add compatible projectile entity IDs from gun mods. Hitscan weapons have no entity to update. |
| wind_heavy | Trident, ender pearl |
| wind_medium | Arrow, spectral arrow |
| wind_light | Egg, snowball |

Install Core 0.1.12-dev and Weather 0.1.4-dev on both sides. Add Ambience 0.2.0-dev.12 on the client only for hanging signs. For chains, lanterns and vegetation use Iris and the matching Vesper pack. The client takes the eight nearest valid attachments within a 19 × 17 × 19 search box and follows up to 12 vertical chain blocks. Horizontal, submerged and double-ended chains stay fixed. The block collision shape and light grid remain fixed.

For a field check use a crosswind measured by the anemometer. Compare a ceiling sign, a three-chain lantern, a chain fixed at both ends and a sheltered copy. Check text alignment and shadows, then compare arrow and snowball impacts downrange with the same launch velocity. Avoid changing the server wind grid to force a result.

## Client weather API (NeoForge 1.21.1)

Weather owns sampling, projectile physics and the optional play-to-client channel `principia_weather:local` v1. No Iris or Ambience classes are required. Every 10 ticks the server sends east and south velocity (two floats, m/s) and an unsigned day byte. Zero means wind only. Every 20 ticks the day is 1–96 and two floats follow (°C, relative humidity). Outside the atmosphere model wind is zero and climate values are NaN.

Subscribe to `dev.xpotato.mc.weather.LocalWeatherEvent` on the NeoForge game bus on the client game thread. Use its level for world-scoped state. Ambience handles interpolation, shelter, pendulum motion and Iris uniforms. Vesper 0.3.3-rc.2 draws the result. Old Ambience channels are not sent. Upgrade both mods together.
