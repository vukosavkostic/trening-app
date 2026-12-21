# Online AI coach: predlog

## Šta je

Online AI coach je nadogradnja lokalnog coacha. Lokalna pravila ostaju i rade bez interneta. Kad je internet uključen i ti to dozvoliš, aplikacija pošalje sažetak tvojih treninga jezičkom modelu (Claude), a on vrati predloge napisane za tebe, sa razlogom i konkretnim izmenama plana.

Razlika od lokalnog coacha: lokalna pravila vide jednu stvar odjednom (pauza, setovi, proteini). AI vidi celu sliku, povezuje stvari i objašnjava ih tvojim rečima. Na primer: „Bench stoji jer su ti pauze kratke, a ove nedelje si imao manje treninga nego obično".

## Ciljevi

1. Da napreduješ u snazi i mišićima, bez povreda.
2. Da plan prati tvoj stvarni napredak, a ne obrnuto.
3. Da redovno treniraš, i posle pauze.
4. Da svaki predlog bude kratak, jasan i proverljiv.

## Cilj treninga

U Podešavanjima biraš cilj: **Snaga**, **Mišići**, **Skidanje kilaže** ili **Sve tri**. Podrazumevano je Sve tri.

- **Snaga:** manje ponavljanja (3 do 6), duže pauze (3 min), napredak se meri procenjenim 1RM.
- **Mišići:** 6 do 12 ponavljanja, 10 do 20 setova po mišiću nedeljno, pauze 2 do 3 min.
- **Skidanje kilaže:** čuvanje težina na treningu, proteini 1,6 g po kg, gubitak do 1% kilaže nedeljno.
- **Sve tri:** coach daje uravnotežene predloge i kod svakog kaže na koji cilj se odnosi.

## Na osnovu čega radi

Sažetak koji aplikacija napravi na telefonu, za poslednjih 8 do 12 nedelja:

- treninzi: datum, trajanje, plan
- po vežbi: težine, ponavljanja, tip seta, stvarne pauze, procenjeni 1RM i njegov trend
- setovi po mišiću nedeljno
- koliko često treniraš i nedeljni cilj
- kilaža i njen trend
- kalorije i proteini, ako ih unosiš
- tvoj cilj (vidi Cilj treninga ispod) i oprema koju imaš
- šta su lokalna pravila već predložila

Ne šalje se: slike tela, ime, mejl, Notion podaci, beleške.

## Šta predlaže

- **Za sledeći trening:** težina i ponavljanja po vežbi, pauza, šta preskočiti ako si umoran.
- **Za nedelju:** koliko setova po mišiću, raspored dana, lakša nedelja kad treba.
- **Za plan:** zamena vežbe koja stoji, novi raspon ponavljanja, dodat ili skinut set.
- **Za ishranu:** proteini i tempo skidanja kilaže, samo ako unosiš hranu.
- **Odgovori na pitanja:** možeš da pitaš „zašto mi stoji čučanj" i dobiješ odgovor iz tvojih podataka.

## Kako predlaže

- Najviše 3 predloga odjednom, najvažniji prvi.
- Svaki predlog ima naslov sa onim što treba uraditi, jednu rečenicu objašnjenja i razlog koji se otvara na dodir.
- Brojevi su uvek iz tvojih podataka, nikad izmišljeni.
- Ako nema dovoljno podataka, kaže to i ne predlaže ništa.
- Isti predlog se ne pojavljuje na dva mesta: nedeljni na Coach ekranu, za vežbe na kraju treninga.

## Šta menja

AI ništa ne menja sam. Izmena plana dolazi kao predlog sa dugmetom **Prihvati** ili **Odbij**. Tek kad prihvatiš, aplikacija upiše izmenu u plan. Svaka prihvaćena izmena se pamti, pa može da se vrati.

## Kada radi

- Posle završenog treninga, za blok Za sledeći put.
- Jednom nedeljno, za nedeljni pregled.
- Kad postaviš pitanje.

Ne radi u pozadini stalno, da ne troši bateriju, internet i novac.

## Granice i sigurnost

- Lokalna pravila su ograda: ako AI predloži nešto preko njih (na primer skok težine veći od 10%, ili više od 25 setova nedeljno za mišić), aplikacija to ne prikaže.
- Ne daje medicinske savete. Kod bola ili povrede kaže da se javiš lekaru.
- Bez interneta ili kad AI ne odgovori, radi samo lokalni coach.

## Privatnost

- Online coach je isključen dok ga ti ne uključiš u Podešavanjima.
- Pre prvog slanja prikaže tačno šta se šalje.
- Podaci se šalju samo Anthropic API-ju, preko šifrovane veze.
- Anthropic čuva poslate zahteve prema svojim uslovima za API. Pre uključivanja aplikacija prikaže link ka tim uslovima.

## Tehnički predlog

- **Model:** Claude Haiku 5.5 (`claude-haiku-5-5`). Najjeftiniji je od trenutnih modela (0,10 $ za milion ulaznih i 0,50 $ za milion izlaznih tokena), a dovoljno dobar za ovaj posao: podaci su mali i već sređeni na telefonu, a pravila i provere rade lokalno. Nivo razmišljanja (effort) je srednji. Ako se pokaže da saveti nisu dovoljno dobri, sledeći korak je Sonnet 5.6, oko 20 puta skuplji.
- **Odgovor u tačnom obliku:** model vraća predloge kao strukturisan JSON po šemi (structured outputs), tako da aplikacija može da proveri svaki broj i da ponudi dugme Prihvati samo za ispravne izmene.
- **Izmene plana kao alat:** model dobija alat „predloži izmenu plana" sa tačnim poljima (vežba, težina, setovi, raspon). Aplikacija proverava predlog i pita tebe pre upisa.
- **Ključ za API:** zalepiš svoj Anthropic ključ u Podešavanjima. Čuva se šifrovan u Android Keystore, isto kao Notion token, nikad u APK-u. Može da se ukloni jednim dugmetom. Aplikacija poziva Anthropic API direktno, bez servera.
- **Troškovi:** jedan poziv posle treninga i jedan nedeljno. Jedan poziv je oko 5.000 ulaznih i do 2.000 izlaznih tokena, što je oko 0,2 centa. Za 4 treninga nedeljno to je manje od 5 centi mesečno. Aplikacija prikazuje potrošnju u Podešavanjima.

## Faze

1. Nedeljni pregled na Coach ekranu, samo tekst, bez izmena plana.
2. Blok Za sledeći put na kraju treninga.
3. Predlozi izmena plana sa Prihvati i Odbij.
4. Pitanja coachu.

## Odluke

- Ključ: tvoj Anthropic ključ, zalepljen u aplikaciju.
- Model: najjeftiniji koji je dovoljno dobar, Claude Haiku 5.5.
- Cilj: bira se u Podešavanjima (vidi Cilj treninga).
