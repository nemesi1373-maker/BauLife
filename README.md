# BauLife – progetto Android multi-cane

## Apertura
1. Installa Android Studio.
2. Apri questa cartella con **Open**.
3. Attendi la sincronizzazione Gradle.
4. Avvia su un emulatore o su un telefono Android con debug USB attivo.

## Funzioni presenti
- Elenco iniziale **I miei cani** con possibilità di aggiungere più schede.
- Profilo separato per ogni cane.
- Home dedicata al cane selezionato, con accesso a Salute e Alimentazione.
- Collare antiparassitario: data di applicazione, durata in mesi e data prevista di scadenza.
- Pastiglie: più promemoria mensili per ciascun cane.
- Alimentazione: peso iniziale, consumo giornaliero, stima delle scorte e soglia visiva di 1 kg.
- Dati locali separati per cane tramite archivi dedicati.
- Controllo giornaliero delle scadenze tramite WorkManager e notifiche Android.

## Avvertenze e prossimi sviluppi
Questo è un progetto sorgente iniziale, non un APK già compilato. Va aperto e verificato in Android Studio e testato su dispositivi reali.
Le notifiche periodiche di WorkManager non sono allarmi al minuto esatto e possono essere differite dalle politiche energetiche Android.
Prima della distribuzione occorre completare test, gestione dei permessi, modifica delle somministrazioni, calendario visuale, foto e dati anagrafici completi dei cani, gestione accurata del cambio mese, icona adattiva, privacy e accessibilità.
Il consumo del cibo è una stima basata sui grammi giornalieri e sui giorni trascorsi dall'apertura; va aggiornato quando cambia la razione o si apre un nuovo sacco.
