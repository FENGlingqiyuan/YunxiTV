# Yunxi TV

[English](README.md) | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **Latina**

Yunxi TV est levis lusor Androidis pro canalibus vivis, paginis interretialibus et pelliculis localibus. In televisione et telephono in forma transversa uti potes. Sine praeconio, sine ratione, sine onere in nubem.

> **Nota de televisione:** Yunxi TV maxime ad usum in televisione destinatur. Solum in **TCL 65V69E (Android 9)** probata est. **Aliae notae televisionum nondum probatae sunt**; claves remotae, cursus et dispositio imaginis differre possunt. Nomen televisionis et versionem Android nuntia.

**Versio novissima:** 1.17.0 · **Systema:** Android 8.0 vel superius (API 26) · **Orientatio:** transversa

**[Librum APK novissimum descende](https://github.com/FENGlingqiyuan/YunxiTV/releases/latest)** · [Omnes versiones](https://github.com/FENGlingqiyuan/YunxiTV/releases) · [Notae versionis](docs/RELEASE_NOTES.md)

![Imago Yunxi TV](docs/preview.png)

## Instalratio

1. Aperi [Releases](https://github.com/FENGlingqiyuan/YunxiTV/releases/latest) atque `YunxiTV-1.16.0-TV.apk` (aut ZIP installationis) descende.
2. Cum Android rogat, permitte installationem applicationum ex fonte ignoto, deinde APK installa.
3. Si versionem antiquiorem superscribis, canales et optiones tui servantur.

## Usus brevis

### 1. Canales adde

Aperi **Canales et sectiones** (partem sinistram lusoris tange, aut in telephonio remoto OK preme).

- **＋ Canalem vivum / paginem adde**: nomen sectionis scribe, deinde singulis lineis `Nomen canalis URL` pone. Lusor ipse genus cognoscit: nexus `.m3u8`, `.m3u`, `.flv`, `.ts`, `.mpd`, `.mp4` aliique fontes medii (aut RTSP/RTMP) fiunt **Canalis vivus**; ceteri nexus HTTP/HTTPS fiunt **Pagina**; integrum indicem M3U/M3U8 fit Canalis vivus.
- **＋ TXT adde**: aptum est longis indicibus, praesertim cum in televisione remoto clavum 200 tantum litteras accipere possit.
  - **Ex memoria televisionis elige**: explorator proprius aperitur (Download primum ostenditur; `.txt`, `.m3u`, `.m3u8` et plicae videntur; ad `/storage` ascendere potes ut claves USB invenias).
  - **Per paginam ad televisionem mitte**: televisio `http://IP-televisionis:porta/` ostendit. Telephono in eadem rete Wi-Fi, illum locum aperi, TXT elige aut verba insere atque mitte. Televisio tunc paginam importationis aperit. Data in rete locali manent (maxime 2 MB).
- **＋ Sectio nova** et **Sectio pellicularum** sectiones vacuas aut plicas pellicularum localium addunt.
- Optiones singulae paginae per **Optiones** iuxta eam aperiuntur. Rotella sectionis ad nomen mutandum, movendum, copiandum vel delendum est.

### 2. Canere

- Partem sinistram tange ut indicem canalium, dextram ut optiones generales aperias.
- Sursum deorsumque trahe (aut clavibus directionis utere) ut canalem mutes.
- In pelliculis localibus medium tange: vectis cursus apparet, celeritas 0.5x–2.0x mutari potest.
- In remoto televisionis claves rotellae **8 sursum, 0 deorsum** esse solent. Aliae claves et celeritas in Optionibus mutari possunt. Cum cursor ad marginem indicis pervenit, index ipse movetur.
- Rotella sectionis etiam **Omnia viva / omnes paginas / omnia copia (nomen + URL)** praebet: lineae forma `Nomen canalis http://…` in serinium transferuntur, quas in fenestram additionis inserere potes.

### 3. Optiones cuiusque paginae

Quaeque pagina sua **Optiones paginae** habet.

- **Modus telephonici / modus computatri**: signum lusoris et latitudinem ostensionis telephoni aut computatri legit.
- **Video paginae sponte in totum amplifica**: video HTML5 ludente totam tabulam implet; ubi sistitur aut finitur, forma prior redit.
- **Lusio nativa ExoPlayer (experimentum)**: **initio clausa est**.
  - Clausa: semper pagina originalis adhibetur.
  - Aperta: pagina primum oneratur. Cum pagina `.m3u8` / `.m3u` petit, lusor ad ExoPlayer nativum transire conatur, etiam caput Referer, User-Agent, Cookie similia transferens.
  - Si lusio nativa fallitur aut intra fere **10 secunda** imago non apparet, lusor sponte ad paginam originalem redit.
  - Canalem et eius URL servatum non mutat.

> **Nota limitis:** in examinatione, m3u8 mobile quod lusor publicus CCTV pro CCTV14 petivit, in ExoPlayer diu in statu exspectandi mansit, quamquam data iam in memoria erant et decodificatores parati erant, nec imago apparuit. Pro CCTV14, **Lusio nativa ExoPlayer** clausa teneatur et pagina originalis adhibeatur. Aliae paginae HLS ordinariae probari possunt.

### 4. Novam versionem quaere

- Aperi **Optiones**, ad infimum labere, atque **Novam versionem quaere** preme.
- Quotiens applicatio incipit, GitHub Releases etiam tacite petitur. Solum si versio recentior exstat, fenestra renovationis claudi potest; si iam novissima habetur, nihil apparet.
- **Descende et renovare** preme: APK ex GitHub descende; ubi perfectum est, systema installatorem aperiet. In Android 8+, si rogatur, Yunxi TV installationem applicationum ex fonte ignoto permitte, dein confirma.

## Quid novi

### Yunxi TV 1.17.0

- **Nova res: versionem in applicatione quaerere.** In imo **Optionum** preme **Novam versionem quaere**; applicatio versionem novissimam GitHub petet et cum tua comparabit.
- **Quaestio sponte in initio:** quotiens applicatio incipit, GitHub Releases tacite petitur. Solum si versio recentior exstat, fenestra renovationis claudi potest; si iam novissima est, nihil apparet.
- **Descendere et installare:** post confirmationem APK novum ex GitHub descenditur (progressus ostenditur, abrumpere potes), deinde installator systematis aperietur. In Android 8+, si rogatur, Yunxi TV installationem applicationum ex fonte ignoto permitte.

#### Yunxi TV 1.16.0

- **Correctio telephoni:** rotella sectionis in Canales et sectiones nunc compacta est. Ad octo actiones simul in tabula ostenduntur; actio ultima **Sectionem dele** non amplius abscisa est.
- Ab 1.15.0: fenestra Optionum paginae in parvis telephonis tabulis volvi potest, ut clavis infima et **Servare optiones** attingantur.
- Ab 1.14.0: clavis **Lusio nativa ExoPlayer (experimentum)** pro singulis paginis, cum reditu sponte post decem secunda.

### Praecipua ab 1.4.0

- Una fenestra **Canalem vivum / paginem adde**, quae genus fontis ipse cognoscit.
- **TXT adde** ex memoria televisionis (explorator proprius) vel per paginam telephoni in eadem Wi-Fi.
- Claves rotellae mutabiles, cursus sponte in marginibus, correcta mensa telephoni.
- Manent: video paginae sponte in totum, modi telephonici/computatri, copia nominis + URL, celeritas pellicularum localium, probatio celeritatis, octo linguae et themata.

## Notae

- Canales, sectiones et optiones in loco privato applicationis servantur; index canalium tuus in rete non mittitur.
- Si errorem nuntias aut rem novam rogas, in GitHub Issues huius repositorii scribe.
