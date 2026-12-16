// Controllo del formato degli identificativi UUID (rilevazioni e foto hanno UUID creati sul telefono).
const { ErroreApi } = require('../errori');

const FORMATO_UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

function uuidDa(req) {
  if (!FORMATO_UUID.test(req.params.id)) throw new ErroreApi(400, 'Identificativo non valido');
  return req.params.id;
}

module.exports = { uuidDa, FORMATO_UUID };
