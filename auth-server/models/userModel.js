const { getDb } = require('../db');

function findByEmail(email) {
  const db = getDb();
  return new Promise((resolve, reject) => {
    db.get('SELECT id, email, passwordHash, name FROM users WHERE email = ?', [email], (err, row) => {
      if (err) return reject(err);
      resolve(row || null);
    });
  });
}

function createUser({ email, passwordHash, name }) {
  const db = getDb();
  return new Promise((resolve, reject) => {
    db.run('INSERT INTO users (email, passwordHash, name) VALUES (?, ?, ?)', [email, passwordHash, name], function (err) {
      if (err) return reject(err);
      resolve({ id: this.lastID, email, name });
    });
  });
}

module.exports = {
  findByEmail,
  createUser,
};
