# Principia Weather

Minecraft Java 1.21.1 / NeoForge 21.1.268。Core が必須。Artisans、Cultivation、Vitalis、Disaster は不要。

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
