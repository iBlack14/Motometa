/**
 * MotoMeta • Sincronización automática de Gmail (Efectibank) -> Firestore
 *
 * Pasos para activarlo en https://script.google.com (1 sola vez):
 * 1. Crea un proyecto nuevo en https://script.google.com y pega todo este código.
 * 2. En Firebase Console -> Configuración del proyecto -> Cuentas de servicio ->
 *    "Generar nueva clave privada" (descarga el archivo JSON).
 * 3. Llena PROJECT_ID, CLIENT_EMAIL, PRIVATE_KEY y FIREBASE_UID abajo.
 *    (Tu FIREBASE_UID lo copias directo en MotoMeta -> Cuentas -> "Copiar mi UID").
 * 4. Ejecuta la función `syncEfectibankEmails` una vez para dar permiso a Gmail.
 * 5. En el menú izquierdo "Activadores" (reloj) -> Agregar activador:
 *    - Función: syncEfectibankEmails
 *    - Fuente del evento: Según tiempo -> Por minutos -> Cada 1 minuto (o cada 5 minutos).
 */

const PROJECT_ID = 'TU_FIREBASE_PROJECT_ID';
const CLIENT_EMAIL = 'firebase-adminsdk-xxxx@TU_PROJECT_ID.iam.gserviceaccount.com';
const PRIVATE_KEY = '-----BEGIN PRIVATE KEY-----\nPEGA_AQUI_TU_PRIVATE_KEY\n-----END PRIVATE KEY-----\n';
const FIREBASE_UID = 'PEGA_AQUI_TU_UID_DE_MOTOMETA';

function syncEfectibankEmails() {
  const threads = GmailApp.search('from:notificaciones@efectiva.com.pe is:unread', 0, 10);
  if (!threads.length) return;

  const token = getFirestoreAccessToken_();

  for (const thread of threads) {
    const messages = thread.getMessages();
    let anyProcessed = false;

    for (const msg of messages) {
      if (!msg.isUnread()) continue;

      const body = msg.getPlainBody() || '';
      const amountMatch = body.match(/Monto\s+recibido\s*:?\s*(?:S\/|PEN)?\s*([0-9]+(?:[.,][0-9]{1,2})?)/i);
      if (!amountMatch) continue;

      const amount = parseFloat(amountMatch[1].replace(',', ''));
      if (!amount || amount <= 0) continue;

      const senderMatch = body.match(/Enviado\s+por\s*:?\s*([^\r\n]+)/i);
      const dateMatch = body.match(/Fecha\s+y\s+hora\s*:?\s*([^\r\n]+)/i);

      const senderName = senderMatch ? senderMatch[1].trim() : '';
      const rawDate = dateMatch ? dateMatch[1].trim() : '';
      const note = senderName ? ('Efectibank • ' + senderName) : 'Pago Efectibank';

      const docId = 'efectibank_' + msg.getId();
      writePendingPaymentToFirestore_(token, docId, {
        userId: FIREBASE_UID,
        source: 'EFECTIBANK',
        amount: amount,
        senderName: senderName,
        note: note,
        rawDate: rawDate
      });

      msg.markRead();
      anyProcessed = true;
    }

    if (anyProcessed) {
      thread.markRead();
    }
  }
}

function writePendingPaymentToFirestore_(token, docId, data) {
  const url =
    'https://firestore.googleapis.com/v1/projects/' + PROJECT_ID +
    '/databases/(default)/documents/users/' + FIREBASE_UID +
    '/pendingPayments/' + docId;

  const payload = {
    fields: {
      userId: { stringValue: data.userId },
      source: { stringValue: data.source },
      amount: { doubleValue: data.amount },
      senderName: { stringValue: data.senderName },
      note: { stringValue: data.note },
      rawDate: { stringValue: data.rawDate },
      createdAt: { timestampValue: new Date().toISOString() }
    }
  };

  const res = UrlFetchApp.fetch(url, {
    method: 'patch',
    contentType: 'application/json',
    headers: { Authorization: 'Bearer ' + token },
    payload: JSON.stringify(payload),
    muteHttpExceptions: true
  });

  if (res.getResponseCode() >= 300) {
    throw new Error('Firestore error ' + res.getResponseCode() + ': ' + res.getContentText());
  }
}

function getFirestoreAccessToken_() {
  const now = Math.floor(Date.now() / 1000);
  const header = base64Url_(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const claim = base64Url_(JSON.stringify({
    iss: CLIENT_EMAIL,
    scope: 'https://www.googleapis.com/auth/datastore',
    aud: 'https://oauth2.googleapis.com/token',
    iat: now,
    exp: now + 3600
  }));

  const signatureInput = header + '.' + claim;
  const signatureBytes = Utilities.computeRsaSha256Signature(signatureInput, PRIVATE_KEY);
  const jwt = signatureInput + '.' + base64Url_(signatureBytes);

  const response = UrlFetchApp.fetch('https://oauth2.googleapis.com/token', {
    method: 'post',
    payload: {
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
      assertion: jwt
    }
  });

  const json = JSON.parse(response.getContentText());
  if (!json.access_token) {
    throw new Error('No se pudo obtener access_token: ' + response.getContentText());
  }
  return json.access_token;
}

function base64Url_(input) {
  const encoded = typeof input === 'string'
    ? Utilities.base64EncodeWebSafe(input)
    : Utilities.base64EncodeWebSafe(input);
  return encoded.replace(/=+$/, '');
}
