# AI coach: istraživanje i pravila

Ovo je osnova za lokalni coach u aplikaciji (`data/Coach.kt`). Svako pravilo je izvedeno iz ispod navedenih izvora. Pretraga je urađena decembra 2026.

**Napomena o metodu:** radove sam našao preko web pretrage i čitao sažetke i izvode, a ne cele radove. Brojevi u pravilima su namerno zaokruženi i konzervativni. Gde se izvori ne slažu, to je navedeno.

---

## 1. Pravila koja su ugrađena

| # | Pravilo | Prag u aplikaciji | Glavni izvori |
|---|---|---|---|
| 1 | **Stvarna pauza** se meri pri svakom štikliranju seta | vreme od prethodnog štikliranog seta − trajanje seta (~3 s po ponavljanju, 10–60 s); preko 15 min se ne računa | — (merenje) |
| 2 | **Prekratka pauza** | medijan < 90 s **i** pad ponavljanja ≥ 25% na istoj težini, ili višezglobna vežba sa < 60 s → predlog 2–3 min (višezglobne) / 1:30–2 min | P1, P2, P3, P4, P5, P6, P7 |
| 3 | **Predugačka pauza** | medijan > 5 min → može se skratiti na 2–3 min | P1, P8, P9, P10 |
| 4 | **Dvostruka progresija** | svi radni setovi na vrhu raspona iz plana → +2,5 kg | P11, P12 |
| 5 | **Plato** | procenjeni 1RM (Epley) nije porastao 3 treninga zaredom, istorija ≥ 21 dan | P13, P14, P15, P16 |
| 6 | **Nedeljni volumen po mišiću** (frakcioni setovi: glavni 1, sporedni 0,5) | < 4 → „zaostaje“; > 25 → opadajuća korist | P17, P18, P19, P20, P21 |
| 7 | **Volumen po treningu** | > 11 frakcionih setova za mišić u jednom treningu → podeli na 2 dana | P20, P21 |
| 8 | **Učestalost** | velika grupa sa ≥ 8 setova nedeljno, ali samo u jednom treningu → 2× nedeljno | P22, P23, P24, P25 |
| 9 | **Oporavak** | ista grupa: ≥ 6 setova pre < 48 h i ≥ 4 setova danas | P26, P27, P28, P29 |
| 10 | **Do otkaza** | ≥ 50% radnih setova u nedelji „do otkaza“ → stani 1–2 pon. pre otkaza na teškim vežbama | P30, P31, P32, P33, P26 |
| 11 | **Umor → deload** | ≥ 3 vežbe (i ≥ polovina) slabije za 5%+ od proseka prethodna 3 treninga | P34, P35 |
| 12 | **Planirani deload** | 8+ nedelja zaredom bez lakše nedelje (< 60% uobičajenog broja setova) | P34, P35 |
| 13 | **Proteini** | prosek < 0,9 × 1,6 g/kg (bar 3 dana unosa) | P36, P37 |
| 14 | **Brz gubitak kilaže** | > 1% telesne mase nedeljno (prosek poslednjih 7 dana prema danima 14–20 unazad) | P38 |
| 15 | **Povratak posle pauze** | ≥ 14 dana pauze → 10–20% manje težine prvih 1–2 nedelje | P39, P40, P41, P42 |
| 16 | **Doslednost** | ≥ 7 dana bez treninga → podsetnik; niz nedelja sa ispunjenim ciljem | P22, P43, P44 |

Šta **namerno nije** ugrađeno, jer dokazi to ne podržavaju:
- **Redosled vežbi** ne menja rast mišića (P45), samo snagu na prvoj vežbi.
- **Puna amplituda** ili delimična amplituda na dugoj dužini mišića: razlike su male (P46, P47). To je više savet za izbor vežbe nego pravilo.
- **Drop setovi i superseti** daju isti rast za manje vremena (P48, P49). Aplikacija ih ne kažnjava i drop setove ne računa u pad ponavljanja.
- **Zagrevanje** ne utiče na rast (P50, P51). Setovi zagrevanja se ne broje u volumen.
- **RIR/RPE skala** nije uključena, jer aplikacija još ne pita za RIR. Procene su tačnije kod manje ponavljanja i bliže otkazu (P52, P53, P54). Predlog za kasnije: opciono RIR polje.
- **Autoregulacija** (RPE ili brzina) daje istu snagu kao procenti (P55, P56). Zato je jednostavna progresija dovoljna.
- **LLM (ChatGPT i slični)** prave pristojne nacrte plana, ali ih stručnjak mora proveriti (P57, P58, P59). Zato su pravila lokalna i proverljiva, a LLM ostaje opciona nadogradnja.

---

## 2. Aplikacije (12)

| Aplikacija | Kako radi „pametni“ deo | Šta smo preuzeli |
|---|---|---|
| **Fitbod** | Svaki mišić ima procenat oporavka (0–100%) iz zabeleženog rada; potpun oporavak je ~7 dana; progresija koristi istoriju, oporavak, RiR i e1RM. [blog](https://fitbod.me/blog/fitbod-algorithm), [oporavak](https://fitbod.me/blog/muscle-recovery/), [pomoć](https://help.fitbod.me/hc/en-us/articles/360004429814-How-Fitbod-Creates-Your-Workout) | oporavak po grupi mišića (mi strože: 48 h + broj setova) |
| **RP Hypertrophy** | Posle treninga korisnik ocenjuje pump, upalu i opterećenje; aplikacija menja setove i težine iz nedelje u nedelju. [App Store](https://apps.apple.com/us/app/rp-hypertrophy/id1555614554) | ideja za kasnije: ocena posle vežbe |
| **JuggernautAI** | Ocene setova i dnevna provera spremnosti; za powerlifting. [recenzija](https://garagegymreviews.com/juggernautai-review), [Dr. Muscle recenzija](https://dr-muscle.com/juggernaut-workout-app-review/) | — |
| **Dr. Muscle** | Periodizacija za hipertrofiju po istraživanjima (Schoenfeld, Israetel). [poređenje](https://www.sensai.fit/blog/juggernaut-ai-vs-rp-hypertrophy-vs-alpha-progression-2026) | deload logika |
| **Alpha Progression** | Predlog težine i ponavljanja za svaki set iz onoga što je stvarno podignuto, opciono RIR. [blog](https://alphaprogression.com/en/blog/alpha-progression-vs-juggernautai) | progresija po setu (već postoji) |
| **MacroFactor Workouts** (Stronger by Science) | Progresija je **pravilima vođena, ne generativni AI**; svi podaci utiču na predloge. [sajt](https://macrofactor.com/workouts/) | isti pristup: pravila umesto LLM-a |
| **Hevy** | Automatski tajmer odmora po vežbi (−15 s); HevyGPT pravi treninge, ali ne analizira odrađene. [tajmer](https://www.hevyapp.com/features/workout-rest-timer/), [poređenje](https://workout-log-site.pages.dev/vs-hevy) | tajmer sa notifikacijom (v0.23) |
| **Strong** | Najbolji tajmer odmora, kalkulator ploča, 1RM istorija; nema AI coach. [recenzija](https://repreturn.com/hevy-app-review/) | — |
| **Boostcamp** | Gotovi programi poznatih trenera umesto algoritma. [Garage Gym Reviews](https://garagegymreviews.com/best-workout-apps) | — |
| **Gravl** | Adaptivni algoritam po cilju, iskustvu i opremi. [recenzija](https://www.autonomous.ai/ourblog/gravl-app-review), [Fitbod vs Gravl](https://fitbod.me/blog/fitbod-vs-gravl-strength-training-app-review/) | — |
| **Future** | Pravi trener čovek uz aplikaciju (~150–200 $/mes). [SI](https://www.si.com/showcase/fitness/best-personal-training-apps) | — |
| **RepMax** | ML predviđanje kada ćeš dostići rekord (bez objavljene validacije). [App Store](https://apps.apple.com/ng/app/repmax-predict-your-next-pr/id6740342823) | — |

**Zaključak:** najbolje ocenjene aplikacije (MacroFactor Workouts, Alpha Progression, Fitbod) koriste **pravila i statistiku**, a ne generativni AI. LLM se uglavnom koristi samo za pravljenje plana. Naš coach zato radi po istom principu.

---

## 3. Naučni radovi (59)

### Pauza između setova
- **P1** Singer i sar. 2024, *Give it a rest*, Bayes meta-analiza, Front Sports Act Living. Pauze > 60 s daju malo više rasta, verovatno jer čuvaju volumen; preko 90 s nema jasne dodatne koristi. [link](https://www.frontiersin.org/articles/10.3389/fspor.2024.1429789/full)
- **P2** Schoenfeld i sar. 2016, JSCR. 3 min prema 1 min: više snage i debljine mišića kod treniranih. [PubMed](https://pubmed.ncbi.nlm.nih.gov/26605807/)
- **P3** Grgic i sar. 2017, sistematski pregled kratke i duge pauze i hipertrofije, Eur J Sport Sci. [PDF](https://researchgate.net/profile/Brad_Schoenfeld/publication/317832672_The_effects_of_short_versus_long_inter-set_rest_intervals_in_resistance_training_on_measures_of_muscle_hypertrophy_A_systematic_review/links/59a010ad0f7e9b18359db18f/The-effects-of-short-versus-long-inter-set-rest-intervals-in-resistance-training-on-measures-of-muscle-hypertrophy-A-systematic-review.pdf)
- **P4** Akutna studija, 5 setova na 3RM: posle 1 min ponavljanja padaju od 2. seta, posle 2–5 min tek od 3.–4. seta. Preporuka: minimum 2 min. [PubMed 24045632](https://pubmed.ncbi.nlm.nih.gov/24045632/)
- **P5** Pauza i višezglobne prema jednozglobnim vežbama, 10RM: na benču 3–5 min > 1 min. [PubMed 21993029](https://pubmed.ncbi.nlm.nih.gov/21993029/)
- **P6** Ratamess i sar. 2007, pauza i metabolički odgovor na benču. [PubMed](https://pubmed.ncbi.nlm.nih.gov/17237951/), [EJAP](https://dx.doi.org/10.1007/s00421-007-0394-y)
- **P7** Longo i sar. 2022: za rast je presudan volumen, a ne pauza sama po sebi. [PubMed](https://pubmed.ncbi.nlm.nih.gov/35622106/)
- **P8** Grgic i sar. 2018, pauza i snaga, Sports Med. [repo](https://vuir.vu.edu.au/38537/)
- **P9** Meta-analiza 2026, Front Physiol: nema jasnog dokaza da duže pauze daju više maksimalne snage. [vest](https://news-medical.net/news/20261209/Does-resting-longer-between-sets-really-make-you-stronger.aspx)
- **P10** Fiksna prema slobodno izabranoj pauzi: slični rezultati; slobodna pauza često produži trening. [PMC11503322](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC11503322/), [PMC10824307](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC10824307/), [IJES 2026](https://digitalcommons.wku.edu/ijesab/vol15/iss8/23), [Sports Med Open 2023](https://sportsmedicine-open.springeropen.com/articles/10.1186/s40798-023-00601-8)
- Dodatno: 2014 Sports Med pregled (hipertrofija ne zahteva kraće pauze) [PDF](https://link.springer.com/content/pdf/10.1007/s40279-014-0228-0.pdf); Smith benč, 3 min > 1,5 min [PubMed 24665790](https://pubmed.ncbi.nlm.nih.gov/24665790/); pregled faktora dužine pauze [PubMed 17194236](https://pubmed.ncbi.nlm.nih.gov/17194236/); 1 i 3 min na chest/leg pressu [IJES](https://core.ac.uk/download/479291383.pdf); 3 min i više volumena [JSSM](https://www.jssm.org/jssm-08-388.xml-Fulltext); snaga sa dužim pauzama kod treniranih [PubMed 19811949](https://pubmed.ncbi.nlm.nih.gov/19811949/)

### Progresija i 1RM
- **P11** Plotkin i sar. 2022, PeerJ: progresija težinom i progresija ponavljanjima su obe dobre. [PeerJ](https://peerj.com/articles/14142)
- **P12** ACSM 2009, modeli progresije. [PubMed](https://pubmed.ncbi.nlm.nih.gov/19204579/)
- **P13** Tačnost formula za 1RM (Epley, Brzycki): najtačnije ispod 10 ponavljanja. [PMC9465738](https://pmc.ncbi.nlm.nih.gov/articles/PMC9465738), [UNM](https://www.unm.edu/~rrobergs/478PredictionAccuracy.pdf), [PubMed 18714230](https://pubmed.ncbi.nlm.nih.gov/18714230/), [PMC4042664](https://pmc.ncbi.nlm.nih.gov/articles/PMC4042664)
- **P14** Marzagao 2026, arXiv (preprint): formula za 1RM zavisna od težine, iz 303.494 seta u Fitbod logovima. [arXiv](https://arxiv.org/abs/2603.17495)
- **P15** Lopez i sar. 2021, mrežna meta-analiza, MSSE: rast ne zavisi od težine, snaga zavisi. [PubMed](https://pubmed.ncbi.nlm.nih.gov/33433148/)
- **P16** Schoenfeld i sar. 2017, mala i velika težina [PubMed](https://pubmed.ncbi.nlm.nih.gov/28834797/); mala i velika težina i hipertrofija vlakana [PubMed](https://pubmed.ncbi.nlm.nih.gov/33312275/)

### Volumen i učestalost
- **P17** Schoenfeld, Ogborn, Krieger 2017, doza i odgovor nedeljnog volumena. [PubMed](https://www.pubmed.gov/27433992/)
- **P18** Ralston i sar. 2017, nedeljni volumen i snaga. [PubMed](https://pubmed.ncbi.nlm.nih.gov/28755103/)
- **P19** Pelland i sar. 2024/2026, meta-regresije volumena i učestalosti (frakcioni setovi). [SportRxiv](https://sportrxiv.org/index.php/server/preprint/view/460)
- **P20** Remmert i sar. 2025/2026, *Is there too much of a good thing?*: volumen po treningu, opadajuća korist posle ~11 frakcionih setova. [SportRxiv](https://sportrxiv.org/index.php/server/preprint/view/537), [FAU](https://fau.edu/newsdesk/articles/build-muscle-gain-strength-study.php)
- **P21** Progresija nedeljnih setova kod treniranih (doza i odgovor). [PubMed 37796222](https://pubmed.ncbi.nlm.nih.gov/37796222/)
- **P22** **ACSM 2026 Position Stand** (pregled 137 sistematskih pregleda): ~10 setova po mišiću nedeljno, svaki mišić 2× nedeljno, otkaz i periodizacija nisu presudni, najvažnija je redovnost. [ACSM](https://acsm.org/resistance-training-guidelines-update-2026/)
- **P23** Schoenfeld, Ogborn, Krieger 2016, učestalost i hipertrofija. [PubMed](https://pubmed.ncbi.nlm.nih.gov/27102172/)
- **P24** Schoenfeld, Grgic, Krieger 2019, učestalost kad je volumen isti. [PubMed](https://www.pubmed.gov/30558493/); Grgic i sar., pregled [PubMed](https://pubmed.ncbi.nlm.nih.gov/30236847/)
- **P25** Treniranje 3× i 6× nedeljno daje slične rezultate. [PubMed](https://pubmed.ncbi.nlm.nih.gov/30363041/)

### Oporavak
- **P26** Morán-Navarro i sar. 2017, vreme oporavka sa i bez otkaza (otkaz usporava oporavak 24–48 h). [PubMed](https://pubmed.ncbi.nlm.nih.gov/28965198/)
- **P27** Oporavak 48 h posle snage nije potpun (2020). [PMC7532781](https://pmc.ncbi.nlm.nih.gov/articles/PMC7532781/)
- **P28** Oporavak posle benča kod muškaraca i žena. [PubMed](https://pubmed.ncbi.nlm.nih.gov/20625191/); kratak pregled oporavka [PubMed](https://pubmed.ncbi.nlm.nih.gov/18438210/)
- **P29** Pregled faktora mikrociklusa 2024. [PMC11057610](https://pmc.ncbi.nlm.nih.gov/articles/PMC11057610)

### Blizina otkaza
- **P30** Grgic i sar. 2022, JSHS: otkaz nije neophodan. [PMC9068575](https://pmc.ncbi.nlm.nih.gov/articles/PMC9068575)
- **P31** Refalo i sar. 2023, Sports Med: mala korist otkaza, verovatno nelinearna. [PMC9935748](https://pmc.ncbi.nlm.nih.gov/articles/PMC9935748)
- **P32** Robinson i sar. 2024, Sports Med: doza i odgovor za RIR, različito za snagu i rast. [T&F](https://tandfonline.com/doi/full/10.1080/02640414.2024.2321021), [Springer](https://link.springer.com/article/10.1007/s40279-022-01784-y)
- **P33** Gubitak brzine u setu (Jukic i sar. 2023; Hickmott 2022). [Abertay](https://rke.abertay.ac.uk/en/publications/the-acute-and-chronic-effects-of-implementing-velocity-loss-thres/), [PMC9807551](https://pmc.ncbi.nlm.nih.gov/articles/PMC9807551)

### Deload
- **P34** Bell i sar. 2023, Delphi konsenzus o deloadu, Sports Med Open. [PMC10511399](https://pmc.ncbi.nlm.nih.gov/articles/PMC10511399/)
- **P35** Coleman i sar. 2024, PeerJ: nedelja pauze ne smanjuje rast. [PeerJ](https://peerj.com/articles/16777)

### Ishrana
- **P36** Morton i sar. 2018, BJSM, 49 studija: proteini do ~1,6 g/kg. [PubMed](https://pubmed.ncbi.nlm.nih.gov/28698222/)
- **P37** Meta-analiza 2022, J Cachexia Sarcopenia Muscle, 74 studije. [PubMed](https://pubmed.ncbi.nlm.nih.gov/35187864/); raspodela proteina po obroku [PubMed](https://pubmed.ncbi.nlm.nih.gov/29497353/)
- **P38** Murphy i Koehler 2022, Scand J Med Sci Sports: deficit energije koči rast mišića; preko ~500 kcal ga može sprečiti. [PubMed](https://www.pubmed.gov/34623696/)

### Pauza u treningu i povratak
- **P39** Encarnação i sar. 2022, detrening. [MDPI](https://www.mdpi.com/2813-0413/1/1/1)
- **P40** Grgic 2022, detrening kod starijih. [PMC9657634](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC9657634/)
- **P41** Periodični i kontinuirani trening, RCT 2024: posle pauze se brzo nadoknadi. [PubMed](https://pubmed.ncbi.nlm.nih.gov/39364857/)
- **P42** Cumming i sar. 2024, J Physiol, mišićna memorija [PubMed](https://pubmed.ncbi.nlm.nih.gov/39159314/); Psilander 2019 [DiVA](https://www.diva-portal.org/smash/get/diva2%3A1336656/FULLTEXT01.pdf); pregled 2020 [PubMed](https://pubmed.ncbi.nlm.nih.gov/32175681/)

### Doslednost i aplikacije
- **P43** Dugoročna doslednost korisnika aplikacije 2026: rana doslednost predviđa da li neko ostaje. [Frontiers](https://www.frontiersin.org/journals/sports-and-active-living/articles/10.3389/fspor.2026.1855668/full)
- **P44** mHealth intervencije za trening snage, meta-analiza RCT-ova. [PMC12836956](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC12836956/); faktori učešća [PubMed](https://pubmed.ncbi.nlm.nih.gov/28404558/); aplikacija za samopraćenje [PMC4936794](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC4936794/); ponašanje korisnika fitnes aplikacije [PMC12828317](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC12828317/)

### Ostalo
- **P45** Nunes i sar. 2021, redosled vežbi. [PubMed](https://pubmed.ncbi.nlm.nih.gov/32077380/)
- **P46** Wolf i sar. 2023, delimična i puna amplituda. [DOAJ](https://doaj.org/article/99e86b317bec40f5abc2f0008358737e)
- **P47** Kassiano i sar. 2023, amplituda [PubMed](https://pubmed.ncbi.nlm.nih.gov/36662126/); Wolf 2025, duga dužina mišića [SMHS](https://journal.hep.com.cn/smhs/EN/1255452794816139817)
- **P48** Sødal i sar. 2023, drop setovi. [PMC10390395](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC10390395/)
- **P49** Coleman i sar. 2022, drop setovi [DOAJ](https://doaj.org/article/11aedadd407647bd869d527e5fdf64a3); nova meta-analiza [Springer](https://link.springer.com/article/10.1186/s40798-026-01012-1)
- **P50** Ribeiro i sar. 2021, zagrevanje. [Motricidade](https://revistas.rcaap.pt/motricidade/article/view/21143)
- **P51** Setovi zagrevanja, preprint. [SportRxiv](https://sportrxiv.org/index.php/server/preprint/download/559/1219/1136)
- **P52** Zourdos i sar. 2016, RPE skala zasnovana na RIR. [AUT](https://openrepository.aut.ac.nz/items/efef3b25-6701-4fb5-bb82-55fcd2a26027/full)
- **P53** Zourdos i sar. 2021, tačnost RIR u toku seta [PubMed](https://pubmed.ncbi.nlm.nih.gov/30747900/); Halperin i sar. 2022 [Sports Med Open](https://sportsmedicine-open.springeropen.com/articles/10.1186/s40798-022-00526-8)
- **P54** Casanova i sar. 2025, tačnost RIR. [PDF](https://www.rdpc.uevora.pt/rdpc/bitstream/10174/39787/1/2025%20Casanova%20et%20al.%20Accuracy%20in%20predicting%20repetitions%20in%20reserve%20during%20resistance%20training.pdf)
- **P55** Hickmott i sar. 2022, autoregulacija. [PMC8762534](https://pmc.ncbi.nlm.nih.gov/articles/PMC8762534)
- **P56** Helms i sar. 2018, RPE i %1RM [PubMed](https://pubmed.ncbi.nlm.nih.gov/29628895/)
- **P57** Washif i sar. 2024, ChatGPT pravi plan treninga, Biol Sport. [PMC10955742](https://pmc.ncbi.nlm.nih.gov/articles/PMC10955742)
- **P58** Planovi za hipertrofiju koje je napravio generativni AI, Biol Sport. [Termedia](https://www.termedia.pl/A-professional-assessment-of-training-plans-for-muscle-hypertrophy-and-maximal-strength-developed-by-generative-artificial-intelligence,78,56339,1,1.html); GPT-4 virtuelni trener [PMC12261634](https://pmc.ncbi.nlm.nih.gov/articles/PMC12261634)
- **P59** ChatGPT i lični treneri, odgovori na pitanja, JSSM 2026. [JSSM](https://www.jssm.org/jssm-25-235.xml-Fulltext); doslednost LLM-ova za propisivanje vežbanja, arXiv 2026 [arXiv](https://arxiv.org/pdf/2604.19598.pdf)
- Starije osobe: volumen i mišići, mreža od 151 RCT-a [PubMed](https://pubmed.ncbi.nlm.nih.gov/39405023/); sarkopenija [PMC12688407](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC12688407/)
- San i snaga [PubMed](https://pubmed.ncbi.nlm.nih.gov/29422383/); Kong i sar. 2025 [Frontiers](https://www.frontiersin.org/articles/10.3389/fphys.2025.1544286/full)

---

## 4. Sajtovi (22)

1. [Stronger by Science: pauze za rast mišića](https://www.strongerbyscience.com/rest-times-for-muscle-growth/). Najveći rast je sa 1–2 min, razlike u odnosu na duže pauze su male.
2. [Stronger by Science: reps in reserve](https://www.strongerbyscience.com/reps-in-reserve)
3. [Stronger by Science: mišići u deficitu](https://www.strongerbyscience.com/muscle-caloric-deficit/)
4. [Stronger by Science: drop setovi](https://www.strongerbyscience.com/drop-sets/)
5. [Barbell Medicine: pauze](https://www.barbellmedicine.com/blog/rest-periods-during-training/)
6. [NSCA PTQ: kako menjati pauze](https://www.nsca.com/contentassets/fb8a7be6eb174934bb8844703c4de4cc/ptq-10.1.3-how-to-manipulate-rest-intervals-to-maixmize-strength-training-effectiveness.pdf). Za snagu 2–5 min.
7. [ACSM: smernice 2026](https://acsm.org/resistance-training-guidelines-update-2026/)
8. [Examine: koja vežba prva](https://examine.com/conditions/muscle-size-and-strength/faq/which-exercise-should-be-performed-first-in-a-workout)
9. [BarBend: koliko pauze](https://barbend.com/how-long-should-you-rest-between-sets/)
10. [BarBend: broj setova po treningu](https://barbend.com/news/scientifically-correct-number-sets-per-workout/)
11. [BarBend: učestalost za hipertrofiju](https://barbend.com/news/latest-meta-analysis-training-frequency-for-hypertrophy/)
12. [Built With Science: pauza između setova](https://builtwithscience.com/rest-between-sets/)
13. [Fitbod: koliko pauze](https://fitbod.me/blog/how-long-should-you-rest-between-sets/)
14. [Fitbod: volumen, intenzitet, oporavak](https://fitbod.me/blog/tracking-volume-intensity-and-recovery-with-fitbod/)
15. [Peloton: pauza između setova](https://www.onepeloton.com/en-CA/blog/how-long-to-rest-in-between-sets)
16. [Breaking Muscle: pauza](https://breakingmuscle.com/rest-between-sets-how-much-do-you-need/)
17. [MTN Tactical: setovi po treningu](https://mtntactical.com/knowledge/research-review-sets-per-session-have-diminishing-returns-especially-for-strength/)
18. [train.fitness: nisu svi setovi isti (frakcioni setovi)](https://train.fitness/personal-trainer-blogs/not-all-sets-are-created-equal)
19. [Stanford Lifestyle Medicine: težina ili ponavljanja](https://lifestylemedicine.stanford.edu/increasing-weight-or-increasing-reps-can-both-make-you-stronger/)
20. [McMaster: proteini do granice](https://science.mcmaster.ca/protein-supplements-work-to-a-point/)
21. [FAU / EurekAlert: blizina otkaza](https://www.fau.edu/newsdesk/articles/muscle-growth-strength-study)
22. [Garage Gym Reviews: najbolje aplikacije](https://garagegymreviews.com/best-workout-apps) i [fast.io: AI fitness aplikacije 2026](https://fast.io/resources/best-ai-fitness-apps-2026/)

---

## 5. Reddit

**Nije moglo da se pretraži.** Reddit ne dozvoljava pristup alatu za pretragu ([razlog](https://support.anthropic.com/en/articles/8896518-does-anthropic-crawl-data-from-the-web-and-how-can-site-owners-block-the-crawler)), a reddit.com nije dozvoljen ni u mreži ovog okruženja. Zato u ovom dokumentu nema Reddit postova. Dodatna pretraga sa dozvoljenim pristupom je opisana u odgovoru u chatu.

---

## 6. Knjige i ostali resursi

- Brad Schoenfeld, *Science and Development of Muscle Hypertrophy*, 3. izdanje (Human Kinetics, okt. 2026). [izdavač](https://us.humankinetics.com/products/science-and-development-of-muscle-hypertrophy-3rd-edition)
- Eric Helms i sar., *The Muscle and Strength Pyramid: Training* (programiranje). [FitnessVolt lista](https://fitnessvolt.com/best-bodybuilding-books-review/)
- Human Kinetics, *Science and Development of Muscular Strength*. [vodič](https://us.humankinetics.com/blogs/buying-guides/best-hypertrophy-training-resources)
- *Reactive Training Systems Manual* (2008), poreklo RIR/RPE skale (navodi P52).
- Podkast *Muscle Lab: How many sets should I do*. [Buzzsprout](https://www.buzzsprout.com/2611487/episodes/19048538-how-many-sets-should-i-do)
- Preprint server **SportRxiv**, gde se najnoviji radovi pojave pre časopisa. [sportrxiv.org](https://sportrxiv.org)

---

## 7. Šta dalje (nije još urađeno)

1. **Opciono RIR (0–4) po setu.** To je jedan tap posle štikliranja. Tada pravila za progresiju i otkaz rade na pravim podacima, ne samo na tipu seta (P31, P32, P53).
2. **Ocena posle vežbe** (pump, upala), kao u RP Hypertrophy, za automatsko podešavanje broja setova.
3. **Opciono LLM tekst** preko Claude API-ja: model dobija samo sažetak koji pravila već izračunaju i nikad ne izmišlja brojeve (P57–P59).
4. **Pauza i Notion:** nova polja (`doneAt`, `restSec`) se za sada ne šalju u Notion.
