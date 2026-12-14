// Avvio del server (npm start). In produzione sta dietro a nginx con HTTPS sulla VM di ateneo (D5, Figura 2).
const app = require('./app');
const config = require('./config');

app.listen(config.porta, () => {
  console.log(`FieldMate server in ascolto su http://localhost:${config.porta}/api`);
});
