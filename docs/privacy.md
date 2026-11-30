---
title: Informativa sulla privacy di Svegliati
---

# Informativa sulla privacy di Svegliati

*Ultimo aggiornamento: 30 novembre 2026*

Svegliati è un'app Android gratuita e senza pubblicità che ti aiuta a non aprire i social
per abitudine: quando apri un'app che hai scelto di bloccare, mostra per qualche secondo
uno schermo che ti chiede se ti serve davvero.

**In breve: Svegliati non raccoglie, non invia e non condivide nessun dato personale.
Tutto quello che l'app registra resta solo sul tuo telefono.** L'app non ha nemmeno il
permesso di accedere a Internet, quindi tecnicamente non può inviare dati a nessuno.

## Chi è responsabile dell'app

Svegliati è sviluppata da TonyBBDevs, sviluppatore indipendente.
Contatto: <tonybbdevs@gmail.com>

## Uso dell'API Accessibilità (AccessibilityService)

Svegliati usa l'API Accessibilità di Android **solo per sapere quale app è in primo piano**.
Il servizio riceve esclusivamente gli eventi di "cambio di finestra" e da questi usa soltanto
il nome del pacchetto dell'app (per esempio `com.instagram.android`) e il tipo di schermata.

Questa informazione serve a:

- mostrare lo schermo di blocco quando apri un'app che hai scelto di bloccare;
- contare, per le sole app che blocchi, i tentativi di apertura, le volte in cui sei entrato
  comunque e il tempo di utilizzo.

Svegliati **non** legge e **non** salva il contenuto dello schermo: non vede messaggi, post,
foto, password né quello che scrivi. Il servizio è configurato in modo da non poter
nemmeno chiedere al sistema il contenuto delle finestre (`canRetrieveWindowContent="false"`).
Delle app che non hai scelto di bloccare non viene salvato nulla.

Il servizio si attiva solo dopo che hai letto e accettato la spiegazione mostrata nell'app e
lo hai attivato tu nelle impostazioni Accessibilità. Puoi disattivarlo in qualsiasi momento
dalle stesse impostazioni.

## Quali dati vengono salvati sul telefono

Nella memoria privata dell'app, sul tuo telefono, vengono salvati:

- l'elenco delle app che hai scelto di bloccare e le loro impostazioni (testi, durata del timer);
- per ognuna di queste app, un riepilogo giornaliero: numero di tentativi, numero di entrate e
  secondi di utilizzo. Vengono conservati gli ultimi 30 giorni; i dati più vecchi vengono
  cancellati automaticamente;
- la sessione in corso (quale app stai usando dopo aver scelto "Entra lo stesso" e da quando);
- la data in cui hai accettato la spiegazione sull'uso dell'API Accessibilità.

Per aiutarti a capire un eventuale problema, l'app tiene anche un **registro diagnostico
solo in memoria** con gli ultimi eventi ricevuti (per esempio "primo piano
com.instagram.android"), che può comprendere anche le app che non blocchi. Il registro
non viene mai scritto sul disco né inviato e si cancella quando il processo dell'app
termina. Lo vedi solo tu, tenendo premuto il titolo nella schermata principale, e puoi
copiarlo negli appunti se vuoi condividerlo per una segnalazione.

Questi dati:

- **non lasciano mai il telefono** (l'app non ha il permesso Internet);
- sono esclusi dal backup su cloud e dal trasferimento verso un nuovo telefono;
- non vengono usati per pubblicità, profilazione o analisi.

## Se ci scrivi

Con "Manda un commento" (*Altro → Informazioni*) l'app apre la tua app di posta con un
messaggio già pronto, che contiene la versione di Svegliati, la versione di Android e il
modello del telefono. **Svegliati non invia nulla**: il messaggio lo vedi prima, puoi
cambiarlo o cancellarlo, e parte solo se lo invii tu.

Se lo invii, riceviamo il tuo indirizzo email e quello che hai scritto. Li usiamo solo per
risponderti e migliorare l'app. Puoi chiederci di cancellare il messaggio scrivendo allo
stesso indirizzo.

## Condivisione con terze parti

Nessuna. Svegliati non contiene librerie di terze parti, strumenti di analisi, sistemi di
segnalazione degli errori o pubblicità.

## Come cancellare i dati

Puoi cancellare tutti i dati in qualsiasi momento da *Impostazioni del telefono → App →
Svegliati → Spazio di archiviazione → Cancella dati*, oppure disinstallando l'app.
Rimuovendo un'app dalla lista (o disinstallandola), i suoi contatori vengono cancellati
automaticamente entro 30 giorni.

## Minori

Svegliati non è rivolta ai bambini e non raccoglie consapevolmente dati di nessuno, minori compresi.

## Modifiche a questa informativa

Se l'informativa cambia, la nuova versione verrà pubblicata a questo indirizzo con una
nuova data di aggiornamento. Se un cambiamento riguarderà l'uso dell'API Accessibilità,
sarà indicato chiaramente nelle note di aggiornamento dell'app.

## Codice sorgente

Il codice di Svegliati è pubblico e verificabile, con licenza GPL-3.0-or-later:
<https://github.com/TonyBBDevs/svegliati>
