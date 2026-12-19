# Karoo Fuel

A Hammerhead **Karoo 3** extension that reminds you when to **drink** and **eat** during a ride, with a beep, and shows an estimate of how much **stamina** and **fuel** you have left.
Everything is based on temperature, your power and how hard you have been riding.

日本語の説明は [下](#日本語) にあります。

> Unofficial. Not affiliated with Hammerhead, SRAM or Garmin. Built on Hammerhead's [karoo-ext](https://github.com/hammerheadnav/karoo-ext) library and template.

## Screenshots

<img src="docs/images/eat-alert-side-by-side.png" alt="Fuel alert on the Karoo ride screen" width="480">

<img src="docs/images/post-ride-summary.png" alt="Post-ride summary notification in Karoo Control Center" width="360">

## What it does

- **Drink alerts** – a message and two short beeps at an interval that depends on temperature. The amount shown is what you should drink for that interval, scaled by how hard you have been riding.
- **Fuel alerts** – a message and three rising beeps every N kJ of work (default 250 kJ). Work in kJ is roughly the same as kcal burned, so the carbs shown are about 35% of that energy.
- **Sports drink support** – if your bottle has carbs in it (for example a Maurten drink mix), set the carbs per 500 ml in the settings. Drink alerts then show the carbs you get from that amount, and fuel alerts only ask for the rest.
- **Stamina data fields** – an estimate of your short-term and long-term reserves, a bit like Garmin's real-time stamina (but not the same formula).
- **Settings screen** – change every interval and amount, or turn the sound off.
- **Post-ride summary** – when a ride ends, a notification appears in the Karoo's Control Center with a protein target for after the ride, plus ride time, work, carbs taken and the water target.

### Data fields

Add them to a ride page from the data field list (under Karoo Fuel).

| Data field | What it shows |
| --- | --- |
| Drink target | Water (ml) you should have had so far this ride |
| Short stamina | W′ balance (%): energy left above your threshold power. Drains when you ride above it and refills when you ease off |
| Fuel tank | Estimated carbs left in your body (%). Drops faster the harder you ride |
| Fuel time left | Minutes until the fuel tank is empty if you keep this effort (999 = more than that) |

A power meter is recommended. Without one, fuel alerts fall back to a fixed 25 minutes, the water amount ignores effort, and the stamina fields do not update.

## Install (phone only, no PC needed)

1. Install the Hammerhead **Companion** app on your phone and pair it with your Karoo 3.
2. Open the [latest release](../../releases/latest) in your phone's browser.
3. Long-press the `karoo-fuel.apk` link, choose **Share**, and pick the Hammerhead Companion app.
4. Restart the Karoo. The app appears under **Apps → Extensions**.

To update, repeat steps 2–4 (or use the update option on the app's page on the Karoo, if shown). Restart the Karoo after updating so new data fields are registered.

## Use it

1. Open **Karoo Fuel** from **Apps → Extensions** to change settings.
2. Edit a ride profile and add the data fields you want. Menu names can differ between Karoo OS versions.
3. Start a ride. Alerts appear at the top of the ride screen.

## How it works

**Drink**

| Temperature | Water per hour | Alert interval |
| --- | --- | --- |
| below 20°C | 400 ml | 20 min |
| 20–30°C | 600 ml | 15 min |
| 30°C and above | 800 ml | 10 min |

The water you should have by now is added up every few seconds. It is multiplied by an effort factor: your power, smoothed over about 5 minutes, divided by 65% of your threshold power. The factor is limited to 0.6–1.5. Threshold power is the value you set, or the FTP in your Karoo profile (200 W if neither exists).

**Fuel**

An alert comes when the work since the last alert reaches the fuel interval, and at least the minimum time has passed. Carbs per alert = interval (kJ) × 35% ÷ 4 kcal per gram. With the defaults that is about 22 g.

If your drink contains carbs, each drink alert adds ml × (carbs per 500 ml) ÷ 500 grams to a running total. A fuel alert subtracts that total from its carbs amount and shows only the rest. If the drink covered (nearly) all of it, the fuel alert is skipped, and any surplus carries over to the next one. For reference, Maurten Drink Mix 160 is listed at about 40 g of carbs per 500 ml and Drink Mix 320 at about 80 g per 500 ml; check the label of your own product. A lot of a strong mix can add up to more carbs per hour than the gut absorbs well (60–90 g per hour is often quoted), so lower the amount or use a weaker mix if needed.

**Stamina**

Two numbers are calculated once per second while you ride:

- *Short stamina* uses the W′ balance model (Skiba's differential model). Above threshold power it drops by (power − threshold) per second. Below it, it refills in proportion to how far below threshold you are and how empty it is. W′ defaults to 20 kJ.
- *Fuel tank* starts full (or at the level you set) and holds 500 g of carbs by default. Energy burned is taken as the work in kJ (about the same as kcal). The share that comes from carbs rises with effort: about 40% at 55% of threshold, up to 100% at threshold and above. Carbs burned = kcal × share ÷ 4. Each fuel alert is counted as carbs eaten and added back (you can turn this off). *Fuel time left* = carbs left ÷ your recent burn rate.

These are general rules of thumb, not medical or nutrition advice. Sweat rate, glycogen stores and needs differ a lot between people, and yesterday's fatigue is not taken into account, so adjust the numbers to what works for you.

**Post-ride summary**

When a ride ends (rides under 5 minutes are skipped), a notification is added to the Control Center. Karoo's own ride summary screen cannot be changed by extensions, so this is a separate notification.

The protein target is a rule of thumb, in grams per kg of body weight: 0.25 after a short ride, rising to 0.35 after 1,500 kJ or more of work, plus up to 0.05 more for a hard ride (average power from 50% up to 80% of your threshold power), so 0.40 at most. It is rounded to the nearest gram and limited to 15–40 g. Your weight comes from the Karoo profile, or from the setting if you enter one. This is general sports-nutrition guidance, not medical advice; if you have a kidney condition or follow a special diet, ask your doctor or a dietitian.

## Settings

| Setting | Default |
| --- | --- |
| Water per hour (below 20°C / 20–30°C / 30°C+) | 400 / 600 / 800 ml |
| Drink interval (same three ranges) | 20 / 15 / 10 min |
| Adjust water for effort | on |
| Threshold power (0 = use Karoo FTP) | 0 W |
| Fuel interval | 250 kJ |
| Carbs share of energy burned | 35% |
| Minimum time between fuel alerts | 15 min |
| W′ (work above threshold) | 20 kJ |
| Carbs stored in the body | 500 g |
| Fuel tank at the start of a ride | 100% |
| Count fuel alerts as eaten | on |
| Carbs in your drink (g per 500 ml, 0 = water) | 0 |
| Body weight (0 = Karoo profile) | 0 kg |
| Post-ride summary | on |
| Alert sound | on |

## Build

The APK is built by GitHub Actions on every push and published as the `latest` release (`karoo-fuel.apk` and `manifest.json`). The app is signed with a shared debug key (`debug.keystore.b64`) so that updates install over the previous version. This is meant for personal use.

## License

Released under the [Apache License 2.0](LICENSE). This project started from Hammerhead's [karoo-ext-template](https://github.com/hammerheadnav/karoo-ext-template), which is also Apache-2.0 licensed.

---

# 日本語

Hammerhead **Karoo 3** 用の拡張機能です。ライド中に、**水分補給**と**栄養補給**のタイミングを、メッセージとビープ音で知らせます。さらに、**スタミナ**と**燃料**があとどれくらい残っているかの推定も表示します。気温、パワー、運動の強さをもとにしています。

> 非公式の個人プロジェクトです。Hammerhead、SRAM、Garminとは関係ありません。

## 画面

<img src="docs/images/eat-alert-side-by-side.png" alt="Karooのライド画面に出た補給の通知" width="480">

<img src="docs/images/post-ride-summary.png" alt="Karooのコントロールセンターに出たライド後のまとめ通知" width="360">

## できること

- **補水の通知**: 気温に応じた間隔で、メッセージと短いビープ2回でお知らせします。表示される量は、その間隔で飲む目安で、運動強度に合わせて増減します。
- **補給の通知**: 仕事量が一定のkJ（初期値250kJ）に達するたびに、メッセージと音程が上がるビープ3回でお知らせします。kJは消費カロリー(kcal)とほぼ同じ値なので、表示される炭水化物は、その約35%分です。
- **スポーツドリンクへの対応**: ボトルに炭水化物が入っている場合（たとえばMaurtenのドリンクミックス）は、設定で500mlあたりの炭水化物の量を入れます。補水の通知には、その量から摂れる炭水化物が表示され、補給の通知は、足りない分だけを知らせます。
- **スタミナのデータフィールド**: 短期と長期の余力の推定です。Garminのリアルタイムスタミナに近い考え方ですが、計算式は別物です。
- **設定画面**: 間隔や量をすべて変更できます。音のオン・オフもできます。
- **ライド後のまとめ**: ライドが終わると、Karooのコントロールセンターに通知が届きます。ライド後に摂るたんぱく質の目安と、ライド時間、仕事量、摂った炭水化物、水分の目安量が分かります。

### データフィールド

ライドのページに、データフィールドの一覧（Karoo Fuelの中）から追加します。

| データフィールド | 表示する内容 |
| --- | --- |
| Drink target | ライド開始からの、水分の目安量の合計（ml） |
| Short stamina | W′バランス（%）。しきい値パワーを超えて踏むと減り、楽にすると戻ります |
| Fuel tank | 体に残っている炭水化物の推定（%）。強く踏むほど速く減ります |
| Fuel time left | 今の強度のままなら、燃料が尽きるまでの分数（999は、それ以上の意味） |

パワーメーターがあることをおすすめします。ない場合は、補給の通知は25分おきの固定になり、補水量は強度の影響を受けません。スタミナのデータフィールドは更新されません。

## インストール（スマホだけでOK、PC不要）

1. スマホにHammerheadの**Companion**アプリを入れ、Karoo 3とペアリングします。
2. スマホのブラウザで、[最新のRelease](../../releases/latest)を開きます。
3. `karoo-fuel.apk` のリンクを長押しして「共有」を選び、Hammerhead Companionアプリを選びます。
4. Karooを再起動します。「Apps → Extensions」にアプリが表示されます。

更新するときも、手順2〜4を繰り返します（Karooのアプリのページに更新の案内が出ていれば、そこからもできます）。新しいデータフィールドを登録するために、更新したあとはKarooを再起動してください。

## 使い方

1. 「Apps → Extensions」から「Karoo Fuel」を開くと、設定を変更できます。
2. ライドのプロフィールを編集して、使いたいデータフィールドを追加します。メニューの名前は、Karoo OSのバージョンで違うことがあります。
3. ライドを開始します。通知は、ライド画面の上部に表示されます。

## 仕組み

**補水**: 気温ごとに、1時間あたりの水分量と通知の間隔が決まっています（上の表を参照）。「ここまでに飲むべき量」を数秒ごとに足し上げ、運動強度の係数をかけます。係数は、約5分でならしたパワーを、しきい値パワーの65%で割った値で、0.6〜1.5の範囲です。しきい値パワーは、設定した値か、KarooのプロフィールのFTPです（どちらもなければ200W）。

**補給**: 前回の通知からの仕事量が、設定したkJの間隔に達し、かつ最短間隔以上の時間が経つと通知します。炭水化物の量は、「間隔(kJ) × 35% ÷ 4kcal/g」で計算します。初期値では約22gです。

ドリンクに炭水化物が入っている場合は、補水の通知のたびに、「飲む量(ml) × 500mlあたりの炭水化物(g) ÷ 500」を、合計に足していきます。補給の通知では、その合計を差し引いて、残りだけを表示します。ドリンクでほぼ足りているときは、補給の通知を出さず、余った分は次回に持ち越します。参考までに、Maurten Drink Mix 160は500mlあたり約40g、Drink Mix 320は約80gと案内されています。お使いの製品のラベルで確認してください。濃いミックスをたくさん飲むと、1時間あたりの炭水化物が、体が吸収できる量（60〜90gとよく言われます）を超えることがあります。その場合は、量を減らすか、薄いミックスにしてください。

**スタミナ**: 走っている間、1秒ごとに2つの数字を計算します。

- *Short stamina* は、W′バランスのモデル（Skibaの微分モデル）を使います。しきい値パワーを超えると、「パワー − しきい値」の分だけ毎秒減ります。下回ると、しきい値からの差と、減っている度合いに比例して回復します。W′の初期値は20kJです。
- *Fuel tank* は、満タン（または設定した量）から始まり、初期値では炭水化物を500g蓄えている想定です。消費エネルギーは、仕事量(kJ)をそのままkcalとみなします。そのうち炭水化物が占める割合は、強度とともに上がり、しきい値の55%で約40%、しきい値以上で100%です。炭水化物の消費量は「kcal × 割合 ÷ 4」です。補給の通知は、食べたものとして加算します（オフにもできます）。*Fuel time left* は、「残りの炭水化物 ÷ 最近の消費速度」です。

数値は一般的な目安で、医療や栄養の助言ではありません。汗の量、グリコーゲンの貯蔵量、必要量は人によって大きく違います。前日までの疲労も考慮していません。自分に合うように設定を調整してください。

**ライド後のまとめ**

ライドが終わると（5分未満のライドは出しません）、コントロールセンターに通知を追加します。Karoo標準のライド後サマリー画面は、拡張機能からは変更できないので、別の通知にしています。

たんぱく質の目安は、一般的な目安です。体重1kgあたり、短いライドの後は0.25g、仕事量が1,500kJ以上のライドの後は0.35gまで増やします。さらに、強いライド（平均パワーがしきい値パワーの50%から80%に上がるまで）では、最大0.05gを上乗せします。合計は最大でも0.40gです。1g単位に丸めて、15〜40gの範囲にします。体重は、Karooのプロフィールの値を使います。設定で入力すれば、そちらを優先します。一般的なスポーツ栄養の目安で、医療の助言ではありません。腎臓の病気がある方や、食事の制限がある方は、医師や管理栄養士に相談してください。

## 設定（初期値）

上の「Settings」の表を参照してください。

## ビルド

APKは、プッシュのたびにGitHub Actionsで自動ビルドされ、`latest` のReleaseに公開されます（`karoo-fuel.apk` と `manifest.json`）。更新を上書きインストールできるように、共通のデバッグ用の鍵（`debug.keystore.b64`）で署名しています。個人利用を前提としています。

## ライセンス

[Apache License 2.0](LICENSE) で公開しています。このプロジェクトは、Hammerheadの [karoo-ext-template](https://github.com/hammerheadnav/karoo-ext-template)（同じくApache-2.0）をもとに作っています。
