# Online AI coach: predlog

## Šta je

Online AI coach je nadogradnja lokalnog coacha. Lokalna pravila ostaju i rade bez interneta. Kad je internet uključen i ti to dozvoliš, aplikacija pošalje sažetak tvojih treninga jezičkom modelu (Claude), a on vrati predloge napisane za tebe, sa razlogom i konkretnim izmenama plana.

Razlika od lokalnog coacha: lokalna pravila vide jednu stvar odjednom (pauza, setovi, proteini). AI vidi celu sliku, povezuje stvari i objašnjava ih tvojim rečima. Na primer: „Bench stoji jer su ti pauze kratke, a ove nedelje si imao manje treninga nego obično".

## Ciljevi

1. Da napreduješ u snazi i mišićima, bez povreda.
2. Da plan prati tvoj stvarni napredak, a ne obrnuto.
3. Da redovno treniraš, i posle pauze.
4. Da svaki predlog bude kratak, jasan i proverljiv.

## Na osnovu čega radi

Sažetak koji aplikacija napravi na telefonu, za poslednjih 8 do 12 nedelja:

- treninzi: datum, trajanje, plan
- po vežbi: težine, ponavljanja, tip seta, stvarne pauze, procenjeni 1RM i njegov trend
- setovi po mišiću nedeljno
- koliko često treniraš i nedeljni cilj
- kilaža i njen trend
- kalorije i proteini, ako ih unosiš
- tvoji ciljevi (snaga, mišići, skidanje kilaže) i oprema koju imaš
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
- Napomena: najnoviji model (Claude Opus 5.6) zahteva da Anthropic čuva zahteve 30 dana. Ako to ne želiš, može se koristiti starija verzija koja to ne zahteva.

## Tehnički predlog

- **Model:** Claude Opus 5.6 (`claude-opus-5-6`), sa podesivim nivoom razmišljanja (effort). Za pitanja i nedeljni pregled dovoljan je srednji nivo. Jeftiniji model (Haiku) je opcija ako cena bude problem, ali to je tvoja odluka.
- **Odgovor u tačnom obliku:** model vraća predloge kao strukturisan JSON po šemi (structured outputs), tako da aplikacija može da proveri svaki broj i da ponudi dugme Prihvati samo za ispravne izmene.
- **Izmene plana kao alat:** model dobija alat „predloži izmenu plana" sa tačnim poljima (vežba, težina, setovi, raspon). Aplikacija proverava predlog i pita tebe pre upisa.
- **Ključ za API:** ne sme da bude u APK-u. Dve opcije:
  1. Ti uneseš svoj Anthropic ključ, a on se čuva šifrovan u Android Keystore, isto kao Notion token sada. Najjednostavnije za ličnu aplikaciju.
  2. Mali server posrednik koji drži ključ. Potreban ako aplikaciju koristi više ljudi.
- **Troškovi:** jedan poziv posle treninga i jedan nedeljno. Sažetak je mali, pa je cena po pozivu niska. Aplikacija prikazuje potrošnju u Podešavanjima.

## Faze

1. Nedeljni pregled na Coach ekranu, samo tekst, bez izmena plana.
2. Blok Za sledeći put na kraju treninga.
3. Predlozi izmena plana sa Prihvati i Odbij.
4. Pitanja coachu.

## Otvorena pitanja za tebe

- Da li koristiš svoj Anthropic ključ ili želiš server posrednik?
- Da li je u redu da Anthropic čuva zahteve 30 dana zbog najnovijeg modela?
- Koji su ti glavni ciljevi: snaga, mišići ili skidanje kilaže?
