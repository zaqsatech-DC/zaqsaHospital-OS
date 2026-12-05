// Shared event schema definitions consumed by all services via RabbitMQ
// These are documentation contracts — actual publishing is per-service

/**
 * @typedef {Object} AppointmentConfirmedEvent
 * @property {string} eventType   - "APPOINTMENT_CONFIRMED"
 * @property {string} appointmentId
 * @property {string} patientId
 * @property {string} patientName
 * @property {string} patientEmail
 * @property {string} patientPhone
 * @property {string} doctorName
 * @property {string} appointmentTime  - ISO-8601
 * @property {string} department
 * @property {string} tenantId
 * @property {string} branchId
 */

/**
 * @typedef {Object} LabResultReleasedEvent
 * @property {string} eventType   - "LAB_RESULT_RELEASED"
 * @property {string} orderId
 * @property {string} patientId
 * @property {string} patientName
 * @property {string} patientEmail
 * @property {string} patientPhone
 * @property {string} testName
 * @property {boolean} isCritical
 * @property {string} tenantId
 */

/**
 * @typedef {Object} BillingInvoiceIssuedEvent
 * @property {string} eventType   - "BILLING_INVOICE_ISSUED"
 * @property {string} invoiceId
 * @property {string} invoiceNumber
 * @property {string} patientId
 * @property {string} patientName
 * @property {string} patientEmail
 * @property {number} amount
 * @property {string} tenantId
 */

/**
 * @typedef {Object} BedStatusChangedEvent
 * @property {string} eventType   - "BED_STATUS_CHANGED"
 * @property {string} bedId
 * @property {string} bedNumber
 * @property {string} wardName
 * @property {string} previousStatus
 * @property {string} newStatus    - AVAILABLE|OCCUPIED|RESERVED|BEING_CLEANED
 * @property {string} tenantId
 * @property {string} branchId
 */

/**
 * @typedef {Object} MedicationAdministrationDueEvent
 * @property {string} eventType   - "MEDICATION_ADMINISTRATION_DUE"
 * @property {string} administrationId
 * @property {string} orderId
 * @property {string} patientId
 * @property {string} patientName
 * @property {string} bedNumber
 * @property {string} drugName
 * @property {string} dose
 * @property {string} scheduledTime  - ISO-8601
 * @property {string} nurseId
 * @property {string} tenantId
 */

/**
 * @typedef {Object} CriticalAlertEvent
 * @property {string} eventType   - "CLINICAL_CRITICAL_ALERT"
 * @property {string} patientId
 * @property {string} encounterId
 * @property {string} alertType   - "CRITICAL_LAB"|"CRITICAL_VITAL"|"ALLERGY_CONFLICT"
 * @property {string} message
 * @property {string} recipientDoctorId
 * @property {string} tenantId
 */

// Queue names (must match notification-service consumer)
const QUEUES = {
  APPOINTMENT_CONFIRMED:   'appointment.confirmed',
  LAB_RESULT_RELEASED:     'lab.result.released',
  BILLING_INVOICE_ISSUED:  'billing.invoice.issued',
  BED_STATUS_CHANGED:      'ipd.bed.status',
  MEDICATION_DUE:          'medication.administration.due',
  CRITICAL_ALERT:          'clinical.critical.alert',
  DISCHARGE_READY:         'discharge.ready',
  OTP:                     'auth.otp',
  AI_EVALUATE:             'ai.automation.evaluate',
};

module.exports = { QUEUES };
