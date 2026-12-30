# Principia: Weather

[![Release](https://img.shields.io/badge/Release-0.1.4-268555)](https://github.com/xpotato-mc/principia-weather/releases/tag/v0.1.4) ![Minecraft Java](https://img.shields.io/badge/Minecraft_Java-1.21.1-507C3C) ![NeoForge](https://img.shields.io/badge/NeoForge-21.1.268-C65620) [![License](https://img.shields.io/badge/License-Modpack_exception-555)](LICENSE)

地域ごとの気温・湿度・風を計器で測り、地上世界の暦で季節を確認できます。風は飛んでいる矢や雪玉の軌道にも影響します。

**[配布JARとリリースノート](https://github.com/xpotato-mc/principia-weather/releases/tag/v0.1.4)**

Weather は通常の気象と季節を扱います。台風などの災害の発生・進路・被害判定は別の災害MODの担当です。現在の降水はバニラに従います。

## 導入

Java 21、Minecraft Java Edition 1.21.1、NeoForge 21.1.268 を使用します。サーバーとクライアント双方の `mods` に [Core 0.1.12](https://github.com/xpotato-mc/principia-core/releases/tag/v0.1.12) と `principia-weather-neoforge-1.21.1-0.1.4.jar` を入れてください。

環境音や吊り看板の揺れを風に連動させるには、クライアントだけに [Ambience 0.2.0](https://github.com/xpotato-mc/principia-ambience/releases/tag/v0.2.0) を追加します。鎖、ランタン、草木の描画には Iris と [Vesper 0.3.3](https://github.com/xpotato-mc/vesper-shaders/releases/tag/v0.3.3) も必要です。

## 計器と暦の使い方

次の3点を作れる。材料の並べ方は自由で、どれも持ち物画面の2×2枠で作成できる。手に持って空中を右クリックすると、結果がホットバーの上に表示される。クリエイティブでは「道具と実用品」から選べる。

| 道具 | 材料（各1個） | 表示 |
|---|---|---|
| 温湿度計 | ガラス瓶、レッドストーンダスト、銅インゴット | 外気温（°C）と相対湿度（%） |
| 風向風速計 | 羽根、糸、棒、銅インゴット | 風が吹いてくる方角（8方位）と水平風速（m/s） |
| 暦 | 紙、イカスミ、糸 | 地上世界の年、季節、季節内の日付 |

風が南へ進むときは「北の風」と表示する。風速表示は小数第2位以下を切り捨て、0.1 m/s 未満は「ほぼ無風」とする。計器は使用時に現在地の地域気象を読み取る。建物や風車の風上の壁による遮蔽は含まない。通常世界以外では外気の測定ができず、暦は全次元で読める。アイコンはバニラの画像を仮使用している。

## 飛翔体と風

通常世界の上空を飛ぶ対象に、無風時からの水平抗力の差を適用します。1 tick あたりの速度変化は最大 0.012 ブロック/tick です。風上6ブロック以内に遮蔽物または未読込のチャンクがあると影響を止めます。生物、着地済み、静止中、水中、溶岩中の対象は除きます。

エンティティタイプのタグは上から順に優先されます。データパックの `data/principia_weather/tags/entity_type/` から追加できます。

| タグ | 対象 |
|---|---|
| wind_bullet | 初期状態は空。他MODの弾を登録可能。即時着弾方式は対象外 |
| wind_heavy | トライデント、エンダーパール |
| wind_medium | 矢、光の矢 |
| wind_light | 卵、雪玉 |

## 地域気象の取得

サーバースレッドで `WeatherMod.sample(level,pos)` を呼ぶ。通常世界の読み込み済み地点では Core の Atmosphere を返す。境界外、未ロード、他次元は空。気温 K、気圧 Pa、相対湿度 0〜1、東・上・南の風速 m/s。風は流れる向き。密度 kg/m³ は必要時のみ求める。

32 m 格子で移動する二つの気圧場と勾配から地域風を近似する。200 tick ごとの値を時空間補間し、次元ごとに直近 1024 点まで保持する。睡眠で昼夜補正は変わるが、風は経過 tick 基準。参照時だけ計算し、周辺チャンクや不在期間をシミュレートしない。

気温と湿度はバイオーム・昼夜・降水の簡易推定。気圧と気温は標高で補正する。屋内判定、建物による風、上昇気流、天候の変更、プレイヤーへの不利益は含まない。

## 暦と季節

サーバースレッドから `WeatherMod.calendar(level)` を呼ぶと、全次元で共有する地上世界の暦を取得できる。地上世界を取得できない場合は空を返す。地点の指定やチャンクの読み込みは不要。

- 導入時は春の1日目。春夏秋冬は各24日で、1年は96日。年・年内の日・季節内の日は1から数える。既存ワールドの経過日数は遡って加算しない。
- 地上世界の通常の夜明けと睡眠で迎えた朝に1日進む。日の境界はバニラの時刻0。時刻の停止中は暦も停止する。各 tick の開始と終了だけを比較して、時刻コマンドによる飛びや巻き戻しを除外する。進んだ日数はワールドに保存する。
- `WorldCalendar.at(gameTime, dayTime, elapsedDays)` は経過 tick、昼夜の時刻、保存した日数から表示用の値を得る。暦変更コマンドは未実装。

### 季節による外気温の変化（[0.1.5-dev.2](https://github.com/xpotato-mc/principia-weather/releases/tag/v0.1.5-dev.2)）

Core 0.1.12 と開発版の Weather をサーバーとクライアントの両方に入れます。0.1.4 とは入れ替えてください。初回起動後にワールドを閉じ、サーバー側の `config/principia-weather-server.toml` で `seasonalAmplitudeC = 8.0` と設定して再起動します。ワールド別に指定する場合は、そのワールドの `serverconfig` に同名のファイルを置きます。

初期値は 0.0（無効）。0～20 °C の範囲で年間の振幅を指定します。8.0 の場合、春・秋の13日目の朝は補正ゼロ、夏の13日目の朝は +8 °C、冬は −8 °C です。96日周期の正弦波で時刻に応じて連続的に変化します。全バイオーム共通で、補正後の気温は従来の −40～50 °C に収めます。雨雪の種類、気圧、風の計算は変わりません。

温湿度計、クライアントへの気象通知、`WeatherMod.sample` を使う設備や体調管理には補正後の値が届きます。季節の影響を除きたいMODは `WeatherMod.sampleWithoutSeasons(level, pos)` を使用してください。

### 湿度と露点（0.1.5-dev.2）

温湿度計を持ってしゃがみながら空中を右クリックすると、露点と水蒸気分圧が表示されます。気温20 ℃、相対湿度50 %なら露点は約9.3 ℃で、9 ℃の表面は結露しやすいと判定します。

- 季節補正が無効でも、昼夜の湿度計算は変わります。降水がない間は気温の日変化だけでは水蒸気分圧を増やさず、冷えるほど相対湿度が上がります。上限は100 %です。
- 水蒸気分圧の推定には標高補正後の平年気温に季節補正の75 %を加え、その温度の飽和水蒸気圧に降水可能なバイオームでは0.60、乾燥地では0.25を掛けます。降水中は相対湿度を最低90 %に保ちます。これらはゲーム用の仮定です。
- `Moisture.vapourPressurePa(airC, rh)`、`Moisture.dewPointC(airC, rh)`、`Moisture.condensationRisk(airC, rh, surfaceC)` は温度を℃、相対湿度を0～1で受け取ります。気温は−40～50 ℃です。湿度ゼロの露点は負の無限大です。
- 液体の水を基準とした目安です。霜点、結露量、屋内の湿気は計算しません。水や霜のブロックも生成しません。

## 開発

Java 21 で `./gradlew clean check weatherSources` を実行する。ここで作る ZIP は連携用ソース。ゲーム用 JAR と GameTest は [Core](https://github.com/xpotato-mc/principia-core) 側で `./gradlew -PweatherDir=../principia-weather -Pweather_version=0.1.5-dev.2 :weather:build :neoforge:runGameTestServer` を実行する。通常の Core ビルドはハッシュ固定版を使用する。

### クライアント向け気象イベント

NeoForge のゲームイベントバスで `dev.xpotato.mc.weather.LocalWeatherEvent` を購読します。クライアントのゲームスレッドで通知され、対象ワールドは `event.level` です。

通信には任意の `principia_weather:local` v1 を使います。10 tickごとに東・南への風速と日番号を送り、20 tickごとに気温（℃）と相対湿度（0〜1）を加えます。日番号0は風のみ、1〜96は暦の更新です。気象モデルの対象外では風速は0、気温と湿度はNaNです。

## 利用条件

[LICENSE](LICENSE) に従い、公式JARを未改変のままMODパックに同梱できます。元のファイル名と権利表示を保ち、パックの説明またはクレジットに作者名とプロジェクトへのリンクを掲載してください。単体の再配布や改変版の公開は許可していません。

## 配布用JARの検査

[命名規則と公開前の検査手順](JAR-NAMING.md)を参照してください。
