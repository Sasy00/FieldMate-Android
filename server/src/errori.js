// Errore con un codice HTTP: lo lanciano i servizi e il gestore degli errori di app.js lo trasforma in risposta JSON.
// Esempi: 401 non autenticato, 403 non autorizzato (per esempio un membro che non è leader), 404 inesistente.
class ErroreApi extends Error {
  constructor(stato, messaggio) {
    super(messaggio);
    this.stato = stato;
  }
}

module.exports = { ErroreApi };
