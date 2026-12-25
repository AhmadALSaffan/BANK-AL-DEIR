# Design — Enamel

<!-- impeccable:design-doc · seed e7b54839 · world: Enamel (grounded #4) -->

The visual world is **vitreous-enamel signage** — the deep, glossy, keylined enamel
plaques of a Levantine banking hall and civic street. It replaced a dark-charcoal +
mint-neon emerald theme (which sat inside the "near-black + neon accent" AI cluster).
The world is fixed; there is no dark/light toggle. Name, logo (`iconbank`), and the
anti-AI flat principle from PRODUCT.md are preserved; the logo's maroon ring is now the
same family as the theme.

## Ground & color strategy

Committed strategy: a **porcelain** ground with **enamel colour fields owning whole
regions** (nameplate, primary actions), not accents scattered on neutral. Chosen from
the scene: a phone used in daylight, bilingual Arabic/English.

## Palette (named tokens in `values/colors.xml`)

| Token | Hex | Role |
|---|---|---|
| `enamel_oxblood` | `#7A1B2E` | Primary enamel field (nameplate, primary buttons). Echoes the logo ring. |
| `enamel_oxblood_light` | `#8F2436` | Oxblood tint / primary container |
| `enamel_petrol` | `#0E3B3A` | Secondary enamel field (tonal buttons, alternate plaques) |
| `enamel_brass` / `_light` / `_dark` | `#B07E33` / `#CFA255` / `#8A5F22` | Reserved accent: money legends, numerals, active state |
| `porcelain` / `_bright` / `_dim` | `#F1E7D2` / `#F8F1E1` / `#E5D8BC` | Ground, light type on enamel, inset fields |
| `enamel_ink` | `#2A1E16` | Primary text on porcelain |
| `enamel_keyline` | `#33251C` | The dark hairline around every enamel field — the material's signature |
| `signal_green` / `signal_orange` | `#1E6B41` / `#BE4A22` | Received / spent, used **only** for value state |

These map onto the Material 3 tokens (`md_theme_*`) so every screen repaints through the
theme. `colorPrimary` = oxblood, `colorSecondary` = petrol, `colorTertiary` = brass,
`colorOutline` = keyline, `colorSurface` = porcelain. Base parent is
`Theme.Material3.Light.NoActionBar`; status bar is light (dark icons).

## The keyline signature

Every enamel plaque is a saturated (or porcelain) field **bounded by a 1.5dp dark
keyline** (`colorOutline`) — the real tell of vitreous enamel signs. Applied to filled/
tonal/outlined buttons, `MaterialCardView` (`Widget.BankALDeir.Card`), `card_type_bg`
tiles, and the oxblood nameplate (`drawable/enamel_plaque_oxblood`). **Inputs are the one
exception** — `edt_emerald` and the filled `TextInputLayout` stay borderless
porcelain-inset (a standing user preference), so keylines read as "plaque," not "every box
has a border."

## Type

Signage voice: `sans-serif-condensed` (Roboto Condensed) themed app-wide — a civic/transit
signage face. Sentence-case copy (anti-AI principle), condensed and bold for headings.
Money legends are set as tracked brass small-caps (`letterSpacing` ~0.14); balances are
bold porcelain numerals on the oxblood nameplate. Arabic falls back to the system Naskh and
must stay legible — bilingual legends (e.g. `الرصيد · TOTAL BALANCE`) are first-class.
*Future:* self-host a real kufi Arabic plaque face (e.g. Reem Kufi) to fully honor "lean in."

## Shape

Controls & fields 14dp; plaques & cards 18dp; the nameplate 20dp. No elevation/shadow —
depth comes from the keyline and the flat colour fields, never drop shadows or glows.

## Motion & ripple

No ripple anywhere (`colorControlHighlight` transparent); touch is answered with movement.
`common/Motion.kt` is the single motion language, installed once in `App`.

- **Curves.** `Motion.EMPHASIZED` (0.23, 1, 0.32, 1) for anything entering or responding;
  `page_slide` (0.32, 0.72, 0, 1) for pages. Nothing starts slowly.
- **Every screen** staggers its sections in (18dp rise, 38ms apart) and gives every tappable
  view the `button_press` sink. New screens get both with no code.
- **Pages** slide over the one beneath, which drifts back and dims. Mirrored in `anim-ldrtl`.
  Fatora steps use the shorter `step_*` set because they share one background.
- **Tabs** crossfade while the nav bar holds still; the plaque glides across and the page
  shifts in from its tab's side. The bar tucks away when reading down, returns on the way up.
- **Money** rolls to its new value (`Motion.rollMoney`), always as `$1,234.56`.
- **Loading** is a breathing flat `SkeletonView` in the shape of the content, not a spinner.
- **Card carousel** snaps, tilts with the drag, and its dots track the scroll position.
- **Dialogs** use `SheetAnimation`: rise in, drop out faster.
- Uses framework animators only, so the system "remove animations" setting is honoured.

Data on Home and History comes from live listeners. Do not poll: it redraws idle screens.

## Bridge scene

`common/BridgeSceneView` draws the Deir ez-Zor suspension bridge from the logo as a flat
plaque; colours come from `scene*` attributes. It is the brand's one illustration: a light
poster on the Home banner, oxblood behind the portrait on Profile. `pan` moves it one span
per banner page. It is cached as a hardware layer; keep it that way or Home scrolling drops
frames. Banner messages live in `MainPage.bannerPages()`.

## Unlocking

PIN always works. Fingerprint (`security/FingerprintUnlock`) is opt-in: offered once after a
correct PIN, on the Home banner, and in Profile. It opens a hardware-sealed value, so it
resets when a finger is added to the phone, on log out, and is blocked during PIN lockout.

## Coverage status (this build)

- **System-level (all screens, via tokens):** porcelain ground, oxblood/petrol plaques,
  keylines, brass accents, condensed type, light status bar. Verified on onboarding, login,
  signup.
- **Hand-committed:** Home nameplate + promo carousel (`homeCards` DB node); three
  colour action tiles; Profile (portrait on the bridge, fingerprint switch, contact rows);
  Send money (amount typed on the oxblood plaque, live recipient name, review sheet before
  sending); Receive (petrol `TicketLayout` with QR and a tear-off stub, tap to copy);
  PIN page as enamel keypad discs; onboarding image keyline-framed. Transaction amounts use
  the enamel signals (green/orange).
- **Fatora flow:** enamel throughout — landing is an oxblood hero with a category strip;
  menus carry a brass `FATORA` legend; all 9 payment forms use brass signage field labels
  (`FatoraFieldLabel`). No off-palette drawables remained.
- **Cards:** real artwork leads (`CardCatalog.showArt`), in a snapping carousel. A card turns over
  in place (`FlipCardView`, one 520 ms turn that swaps faces at 87 degrees) to show its details.
- **Send and receipt:** sending opens the receipt itself, not a pop-up. The receipt is an oxblood
  ticket with a tear line and the transaction number.
- **Bills:** four colour plaques (petrol, oxblood, brass, porcelain) lead to short forms that share
  `BillFormFragment` and `select_tile`.
- **Add money:** opens at once and says so when the payment server can't be reached.
- **Sheets:** every bottom sheet goes through `common/Sheets.openSheet` and `EnamelSheet`, edge to edge.
- **Codes:** PIN and one-time codes share the same dots; keypads stay left to right in Arabic.
- **Onboarding, sign-in, scanner:** same plaques, bridge scene and keylines.
- **Website:** `D:/BankALDeir-website` uses these colours in 3D. Scrolling crosses the bridge and each
  stop changes the colour field with a hard moving edge, never a blend.
- **Asset to replace:** onboarding photos (`onbording1–3.png`) are dark product mockups;
  redraw as flat enamel illustrations for full coherence.
