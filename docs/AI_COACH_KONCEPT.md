# AI coach – koncept

> Lokalna pravila (sloj A) i čuvanje pauze su urađeni u v0.24 – vidi [AI_COACH_ISTRAZIVANJE.md](AI_COACH_ISTRAZIVANJE.md).

Kratko: **da, moguće je**, i aplikacija već ima skoro sve podatke koji su potrebni. Ovo je predlog kako bi radilo, bez koda.

## 1. Šta coach vidi (podaci koji već postoje)

| Izvor | Šta daje coachu |
|---|---|
| `Workout` | kada je trening bio, koliko je trajao, koji plan |
| `WorkoutSet` | vežba, kg, ponavljanja, tip seta (zagrevanje / drop / do otkaza), urađen ili ne |
| `Exercise` | primarni i sekundarni mišići, oprema, nivo |
| `Routine` / `RoutineExercise` | plan: ciljni setovi, raspon ponavljanja, ciljna kila |
| `TrainingStats`, `ExerciseStats` | nedeljni broj treninga, setovi po mišiću, procenjeni 1RM, volumen |
| `BodyEntry` | kilaža, obimi, % masti (trend) |
| `FoodEntry` + ciljevi | kalorije i proteini po danu |

**Šta nedostaje:** stvarna pauza između setova se ne čuva (tajmer samo odbrojava). Za predloge o pauzama dodati u `WorkoutSet` jedno polje `doneAt` (vreme kada je set štikliran) – pauza = razlika između dva seta. Opciono i RPE / "koliko je ostalo u rezervi" (1–10) po setu, jedan tap.

## 2. Arhitektura – dva sloja

```
Room baza ──► (A) Lokalna analiza (Kotlin, bez interneta) ──► činjenice + signali
                                                              │
                                                              ▼
                                          (B) LLM (Claude API) ──► tekst predloga
```

**(A) Lokalna analiza – pravila, radi uvek, besplatno i privatno**
Računa jasne brojeve i "signale", npr.:
- *Plato:* procenjeni 1RM za vežbu nije porastao 3+ treninga zaredom.
- *Spremno za povećanje:* svi setovi na gornjoj granici raspona ponavljanja → +2.5 kg.
- *Disbalans:* setovi nedeljno po mišiću (grudi 16, leđa 8 → leđa zaostaju; noge 0 ove nedelje).
- *Previše/premalo:* ispod ~10 ili iznad ~22 radna seta nedeljno po mišiću.
- *Pauze:* prosečna pauza na teškim vežbama 60 s, a ponavljanja padaju iz seta u set → predlog 2–3 min.
- *Oporavak:* isti mišić rađen 2 dana zaredom, ili pad performansi uz manjak kalorija / proteina.
- *Doslednost:* nedeljni cilj (npr. 4 treninga) ispunjen / propušten.

Ovo samo po sebi već daje korisne predloge i bez AI-ja. To je i "rezervni mod" kad nema interneta ili ključa.

**(B) LLM sloj – pretvara signale u razgovor**
Aplikacija šalje modelu **sažetak**, ne celu bazu (manje podataka, jeftinije, privatnije):

```json
{
  "cilj": "hipertrofija", "treninga_nedeljno": {"cilj": 4, "zadnje_4_nedelje": [4,3,4,2]},
  "misici_setovi_7d": {"grudi": 16, "leđa": 8, "kvadriceps": 0, "ramena": 12},
  "vezbe": [
    {"ime": "Bench press", "zadnja_3": ["80x8,8,7", "80x8,8,8", "80x8,8,8"], "e1rm_trend": "ravno 3 tr.", "pauza_avg_s": 70}
  ],
  "telo": {"kilaza_trend_4n": "-0.4 kg/ned", "proteini_avg": 110, "proteini_cilj": 150},
  "signali": ["plato:bench", "zaostaju:leđa,noge", "kratke_pauze:bench"]
}
```

Model (Claude preko API-ja) dobija i sistemski prompt: uloga trenera, kratki odgovori na srpskom/engleskom, bez medicinskih saveta, predlozi moraju biti vezani za poslate brojeve.

## 3. Kako izgleda u aplikaciji

1. **Posle treninga (ekran pregleda):** 2–3 kartice
   - "💪 Bench: 3 treninga na 80 kg × 8 – sledeći put probaj 82.5 kg."
   - "⏱ Pauze na bench-u su ti ~70 s, a ponavljanja padaju. Probaj 2 min."
   - "🦵 Ove nedelje nema nogu – sutra je dobar dan za noge."
2. **Nedeljni izveštaj (Dnevnik → Uvidi):** šta je napredovalo, šta stoji, plan za sledeću nedelju; notifikacija nedeljom uveče.
3. **Tokom treninga (lagano):** ispod vežbe "Predlog: 82.5 kg × 8" (već postoji "predložena kila" – coach je samo pametniji).
4. **"Pitaj coacha" chat:** "Zašto mi stoji bench?", "Napravi mi plan za 3 dana nedeljno" → coach može da predloži **izmenu plana** kao dugme *"Primeni na plan"* (koristi postojeći `applyPlanUpdate`).

Svaki predlog ima 👍 / 👎 i "Zašto?" (prikaže brojeve iz kojih je izveden) – da korisnik vidi da nije izmišljeno.

## 4. Privatnost i trošak

- Podaci su sada samo na telefonu → AI je **opcioni**, uključuje se u Podešavanjima uz jasnu poruku šta se šalje.
- Šalje se samo anonimni sažetak (bez imena, slika tela, beleški).
- Ključ: korisnik unese svoj API ključ (kao Notion token, u enkriptovanom skladištu) – aplikacija ostaje besplatna. Alternativa kasnije: mali sopstveni server koji drži ključ i ograničava broj poziva.
- Trošak: jedan nedeljni izveštaj + par predloga posle treninga je mali sažetak od par hiljada tokena → reda veličine centa po pozivu sa manjim modelom (Haiku) za kartice, jači model (Sonnet/Opus) samo za chat i pravljenje plana.
- Keširati odgovor za isti trening (ne pita se model ponovo pri svakom otvaranju).

## 5. Predlog redosleda

1. `doneAt` po setu (stvarne pauze) + opciono RPE. *Mala izmena baze.*
2. Lokalna pravila (A) + kartice posle treninga. *Bez interneta, odmah korisno.*
3. Nedeljni izveštaj (pravila + opciono LLM tekst).
4. LLM sloj i "Pitaj coacha" chat sa "Primeni na plan".
5. Kasnije: podaci sa fitnes narukvice (puls, san) kao dodatni signal oporavka.
