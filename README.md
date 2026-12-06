# Karoo Fuel

A Hammerhead **Karoo 3** extension that reminds you when to **drink** and **eat** during a ride, with a beep.
Alerts are based on temperature and how hard you are riding (power).

日本語の説明は [下](#日本語) にあります。

> Unofficial. Not affiliated with Hammerhead or SRAM. Built on Hammerhead's [karoo-ext](https://github.com/hammerheadnav/karoo-ext) library and template.
## Screenshot

<img src="docs/images/eat-alert-side-by-side.png" alt="Fuel alert on the Karoo ride screen" width="480">
## What it does

- **Drink alerts** – a message and two short beeps at an interval that depends on temperature. The amount shown is what you should drink for that interval, scaled by how hard you have been riding.
- **Fuel alerts** – a message and three rising beeps every N kJ of work (default 250 kJ). Work in kJ is roughly the same as kcal burned, so the carbs shown are about 35% of that energy.
- **Drink target data field** – put it on your ride screen to see the water (ml) you should have had so far this ride.
- **Settings screen** – change every interval and amount, or turn the sound off.

A power meter is recommended. Without one, fuel alerts fall back to a fixed 25 minutes and the water amount ignores effort.

## Install (phone only, no PC needed)

1. Install the Hammerhead **Companion** app on your phone and pair it with your Karoo 3.
2. Open the [latest release](../../releases/latest) in your phone's browser.
3. Long-press the `karoo-fuel.apk` link, choose **Share**, and pick the Hammerhead Companion app.
4. Restart the Karoo. The app appears under **Apps → Extensions**.

To update, repeat steps 2–4 (or use the update option on the app's page on the Karoo, if shown).

## Use it

1. Open **Karoo Fuel** from **Apps → Extensions** to change settings.
2. Edit a ride profile and add the **Drink target** data field (it is listed under Karoo Fuel). Menu names can differ between Karoo OS versions.
3. Start a ride. Alerts appear at the top of the ride screen.

## How it works

**Drink**

| Temperature | Water per hour | Alert interval |
| --- | --- | --- |
| below 20°C | 400 ml | 20 min |
| 20–30°C | 600 ml | 15 min |
| 30°C and above | 800 ml | 10 min |

The water you should have by now is added up every few seconds. It is multiplied by an effort factor: your power, smoothed over about 5 minutes, divided by 65% of your reference power. The factor is limited to 0.6–1.5. The reference power is the FTP in your Karoo profile, or the value you set (200 W if neither exists).

**Fuel**

An alert comes when the work since the last alert reaches the fuel interval, and at least the minimum time has passed. Carbs per alert = interval (kJ) × 35% ÷ 4 kcal per gram. With the defaults that is about 22 g.

These are general rules of thumb, not medical or nutrition advice. Sweat rate and needs differ a lot between people, so adjust the numbers to what works for you.

## Settings

| Setting | Default |
| --- | --- |
| Water per hour (below 20°C / 20–30°C / 30°C+) | 400 / 600 / 800 ml |
| Drink interval (same three ranges) | 20 / 15 / 10 min |
| Adjust water for effort | on |
| Reference power (0 = use Karoo FTP) | 0 W |
| Fuel interval | 250 kJ |
| Carbs share of energy burned | 35% |
| Minimum time between fuel alerts | 15 min |
| Alert sound | on |

## Build

The APK is built by GitHub Actions on every push and published as the `latest` release (`karoo-fuel.apk` and `manifest.json`). The app is signed with a shared debug key (`debug.keystore.b64`) so that updates install over the previous version. This is meant for personal use.

## License

Released under the [Apache License 2.0](LICENSE). This project started from Hammerhead's [karoo-ext-template](https://github.com/hammerheadnav/karoo-ext-template), which is also Apache-2.0 licensed.

---

# 日本語

Hammerhead **Karoo 3** 用の拡張機能です。ライド中に、**水分補給**と**栄養補給**のタイミングを、メッセージとビープ音で知らせます。気温と運動強度（パワー）をもとに判断します。

> 非公式の個人プロジェクトです。HammerheadやSRAMとは関係ありません。

## できること

- **補水の通知**: 気温に応じた間隔で、メッセージと短いビープ2回でお知らせします。表示される量は、その間隔で飲む目安で、運動強度に合わせて増減します。
- **補給の通知**: 仕事量が一定のkJ（初期値250kJ）に達するたびに、メッセージと音程が上がるビープ3回でお知らせします。kJは消費カロリー(kcal)とほぼ同じ値なので、表示される炭水化物は、その約35%分です。
- **「Drink target」データフィールド**: ライド画面に置くと、ライド開始からの水分の目安量（ml）の合計が見られます。
- **設定画面**: 間隔や量をすべて変更できます。音のオン・オフもできます。

パワーメーターがあることをおすすめします。ない場合は、補給の通知は25分おきの固定になり、補水量も強度の影響を受けません。

## インストール（スマホだけでOK、PC不要）

1. スマホにHammerheadの**Companion**アプリを入れ、Karoo 3とペアリングします。
2. スマホのブラウザで、[最新のRelease](../../releases/latest)を開きます。
3. `karoo-fuel.apk` のリンクを長押しして「共有」を選び、Hammerhead Companionアプリを選びます。
4. Karooを再起動します。「Apps → Extensions」にアプリが表示されます。

更新するときも、手順2〜4を繰り返します（Karooのアプリのページに更新の案内が出ていれば、そこからもできます）。

## 使い方

1. 「Apps → Extensions」から「Karoo Fuel」を開くと、設定を変更できます。
2. ライドのプロフィールを編集して、データフィールド「Drink target」を追加します（Karoo Fuelの中に出ます）。メニューの名前は、Karoo OSのバージョンで違うことがあります。
3. ライドを開始します。通知は、ライド画面の上部に表示されます。

## 仕組み

**補水**: 気温ごとに、1時間あたりの水分量と通知の間隔が決まっています（上の表を参照）。「ここまでに飲むべき量」を数秒ごとに足し上げ、運動強度の係数をかけます。係数は、約5分でならしたパワーを、基準パワーの65%で割った値で、0.6〜1.5の範囲です。基準パワーは、KarooのプロフィールのFTPか、設定した値です（どちらもなければ200W）。

**補給**: 前回の通知からの仕事量が、設定したkJの間隔に達し、かつ最短間隔以上の時間が経つと通知します。炭水化物の量は、「間隔(kJ) × 35% ÷ 4kcal/g」で計算します。初期値では約22gです。

数値は一般的な目安で、医療や栄養の助言ではありません。汗の量や必要量は人によって大きく違うので、自分に合うように設定を調整してください。

## 設定（初期値）

上の「Settings」の表を参照してください。

## ビルド

APKは、プッシュのたびにGitHub Actionsで自動ビルドされ、`latest` のReleaseに公開されます（`karoo-fuel.apk` と `manifest.json`）。更新を上書きインストールできるように、共通のデバッグ用の鍵（`debug.keystore.b64`）で署名しています。個人利用を前提としています。

## ライセンス

[Apache License 2.0](LICENSE) で公開しています。このプロジェクトは、Hammerheadの [karoo-ext-template](https://github.com/hammerheadnav/karoo-ext-template)（同じくApache-2.0）をもとに作っています。
