// Notification Service — Node.js / Express
// Consumes RabbitMQ events and dispatches SMS/Email/Push/In-App

const express = require('express');
const amqp = require('amqplib');
const nodemailer = require('nodemailer');
const twilio = require('twilio');
const admin = require('firebase-admin');
const Redis = require('ioredis');
const promClient = require('prom-client');

const app = express();
app.use(express.json());

const PORT = process.env.PORT || 8092;
const redis = new Redis(process.env.REDIS_URL);

// Prometheus
const register = new promClient.Registry();
promClient.collectDefaultMetrics({ register });
const notifSent = new promClient.Counter({
  name: 'notifications_sent_total',
  help: 'Total notifications sent',
  labelNames: ['channel', 'status'],
  registers: [register],
});

// ── SMTP ─────────────────────────────────────────────────────────────────────
const transporter = nodemailer.createTransport({
  host: process.env.SMTP_HOST,
  port: Number(process.env.SMTP_PORT || 587),
  secure: false,
  auth: { user: process.env.SMTP_USER, pass: process.env.SMTP_PASS },
});

// ── Twilio ────────────────────────────────────────────────────────────────────
const twilioClient = process.env.TWILIO_SID
  ? twilio(process.env.TWILIO_SID, process.env.TWILIO_TOKEN)
  : null;

// ── Send helpers ──────────────────────────────────────────────────────────────
async function sendEmail({ to, subject, html }) {
  await transporter.sendMail({ from: process.env.SMTP_USER, to, subject, html });
  notifSent.inc({ channel: 'EMAIL', status: 'SUCCESS' });
}

async function sendSMS({ to, body }) {
  if (!twilioClient) return console.warn('Twilio not configured');
  await twilioClient.messages.create({ from: process.env.TWILIO_FROM, to, body });
  notifSent.inc({ channel: 'SMS', status: 'SUCCESS' });
}

async function sendPush({ token, title, body }) {
  if (!admin.apps.length) return console.warn('FCM not configured');
  await admin.messaging().send({ token, notification: { title, body } });
  notifSent.inc({ channel: 'PUSH', status: 'SUCCESS' });
}

// ── RabbitMQ consumer ─────────────────────────────────────────────────────────
const QUEUES = {
  APPOINTMENT_CONFIRMED: 'appointment.confirmed',
  LAB_RESULT_RELEASED:   'lab.result.released',
  BILL_ISSUED:           'billing.invoice.issued',
  MEDICATION_DUE:        'medication.administration.due',
  DISCHARGE_READY:       'discharge.ready',
  CRITICAL_ALERT:        'clinical.critical.alert',
  OTP:                   'auth.otp',
};

async function startConsumer() {
  try {
    const conn = await amqp.connect(process.env.RABBITMQ_URL);
    const channel = await conn.createChannel();
    channel.prefetch(10);

    for (const [eventName, queue] of Object.entries(QUEUES)) {
      await channel.assertQueue(queue, { durable: true });
      channel.consume(queue, async (msg) => {
        if (!msg) return;
        try {
          const payload = JSON.parse(msg.content.toString());
          await dispatch(eventName, payload);
          channel.ack(msg);
        } catch (err) {
          console.error(`Error processing ${eventName}:`, err.message);
          channel.nack(msg, false, false); // dead-letter
          notifSent.inc({ channel: 'UNKNOWN', status: 'FAILED' });
        }
      });
    }
    console.log('Notification consumer started');
  } catch (err) {
    console.error('RabbitMQ connection failed, retrying in 5s...', err.message);
    setTimeout(startConsumer, 5000);
  }
}

async function dispatch(event, payload) {
  const { patientName, patientEmail, patientPhone, doctorName, appointmentTime,
          invoiceNumber, amount, testName, message, otp } = payload;

  switch (event) {
    case 'APPOINTMENT_CONFIRMED':
      if (patientEmail) await sendEmail({
        to: patientEmail,
        subject: 'Appointment Confirmed — ZAQSA Hospital',
        html: `<p>Dear ${patientName}, your appointment with <b>Dr. ${doctorName}</b> is confirmed at ${appointmentTime}.</p>`,
      });
      if (patientPhone) await sendSMS({
        to: patientPhone,
        body: `Appointment confirmed with Dr. ${doctorName} at ${appointmentTime}. — ZAQSA Hospital`,
      });
      break;

    case 'LAB_RESULT_RELEASED':
      if (patientEmail) await sendEmail({
        to: patientEmail,
        subject: `Your ${testName} Report is Ready`,
        html: `<p>Dear ${patientName}, your lab report for <b>${testName}</b> is now available on the patient portal.</p>`,
      });
      break;

    case 'BILL_ISSUED':
      if (patientEmail) await sendEmail({
        to: patientEmail,
        subject: `Invoice #${invoiceNumber} from ZAQSA Hospital`,
        html: `<p>Dear ${patientName}, your bill of <b>₹${amount}</b> (Invoice #${invoiceNumber}) is ready. Please visit billing.</p>`,
      });
      break;

    case 'CRITICAL_ALERT':
      // Always SMS for critical alerts
      if (patientPhone) await sendSMS({ to: patientPhone, body: `CRITICAL ALERT: ${message}` });
      break;

    case 'OTP':
      if (patientPhone) await sendSMS({ to: patientPhone, body: `Your ZAQSA OTP is ${otp}. Valid 10 minutes. Do NOT share.` });
      break;

    default:
      console.warn(`No handler for event: ${event}`);
  }
}

// ── REST endpoints ────────────────────────────────────────────────────────────
app.get('/health', (_, res) => res.json({ status: 'UP' }));
app.get('/metrics', async (_, res) => {
  res.set('Content-Type', register.contentType);
  res.end(await register.metrics());
});

// Manual send (internal use only, should not be exposed publicly)
app.post('/send', async (req, res) => {
  const { channel, ...payload } = req.body;
  try {
    if (channel === 'EMAIL') await sendEmail(payload);
    else if (channel === 'SMS') await sendSMS(payload);
    else if (channel === 'PUSH') await sendPush(payload);
    res.json({ status: 'sent' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

startConsumer();
app.listen(PORT, () => console.log(`Notification service running on port ${PORT}`));
