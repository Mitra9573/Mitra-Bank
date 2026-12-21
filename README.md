

Mitra Bank — Kafka email and SMS notification module
This is an incremental development module for your Java 21 / Spring Boot / PostgreSQL Mitra Bank backend. React and the existing payment API are unchanged. Six complete Java classes, a new SQL migration, and a properties merge file are provided. The payment integration is three small edits, not a replacement of your current financial service. It sends debit and credit alerts to the registered, verified contact of each account owner after successful transactions. Welcome/registration emails and OTP-reset emails are separate flows; this module does not replace PasswordResetMailService.
0. Safety and prerequisites
First get the existing build, local registration and transfer working. Back up source and database. Use simulated balances and owned test email/phone numbers, not real banking payments. Keep existing password reset, JWT, fraud, ledger, audit and idempotency functionality. Default notifications are disabled, and when enabled the default mode is mock. Mode is recorded in the outbox, so switching a worker from mock to real does not send an old mock event. Do not configure real delivery until you have permission to message each test contact and a provider account that allows the exact message and destination. Your registration validates contact format but does not prove ownership; never send financial information to unverified contacts. The test authorization table below is a controlled development stand-in for a real verification workflow.
1. Windows local Kafka
Install WSL2 if not already present: in an elevated PowerShell, run wsl --status; if missing, run wsl --install, restart, then run wsl --update. Install Docker Desktop from https://docs.docker.com/desktop/setup/install/windows-install/ and start it with the WSL2 Linux container engine. Check docker version and docker info.
Use the official JVM Kafka image, bound to localhost only:
```powershell
docker pull apache/kafka:4.4.0
docker run -d --name mitra-kafka -p 127.0.0.1:9092:9092 apache/kafka:4.4.0
docker logs --tail 100 mitra-kafka
docker exec mitra-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --create --if-not-exists --topic transaction-success-topic --partitions 1 --replication-factor 1
docker exec mitra-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --create --if-not-exists --topic notification-dlt --partitions 1 --replication-factor 1
docker exec mitra-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```
This single-broker example is for local testing. Don't expose port 9092 publicly or remove the container if you need its local data. Restart with docker start mitra-kafka.
2. Add Maven dependency
In your existing pom.xml under dependencies, add:
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-kafka</artifactId>
</dependency>
```
Keep the existing Spring Boot parent managing versions (your supplied parent was 4.2.0), all existing dependencies and Java 21. No extra Twilio/Brevo SDK needed; provider calls use Java HttpClient and your existing Jackson 3 ObjectMapper. The Spring Kafka starter auto-configures KafkaTemplate and listeners. If your ACTUAL Boot version lacks this starter, check its official dependency catalog rather than force a random Spring Kafka version.
3. Database migration
In pgAdmin, run SELECT current_database(); on the database used by your development backend. Your earlier screenshot showed banking_db_6rin, whereas your properties defaulted to banking_db. Check actual DB_URL as well. Run database/03_notification_module.sql once on a backed-up, verified database; if it fails, run ROLLBACK separately. The module assumes public.transactions has from_account/to_account foreign keys, amount, reference_number, status and transaction_id; accounts has account_id and customer_id; customers has customer_id, status, email and phone. The provided entity and repository versions used these names. If yours differ, stop and adapt the queries. No existing rows or balances are changed.
For a test sender and receiver, use the correct real customer IDs in the following optional examples. Run this ONLY after verifying that you control the particular email address and phone number in each test account and consent to receiving alerts. Do not blanket approve customers.
```sql
-- Review ONE test account privately; replace 123 with your test customer ID.
SELECT customer_id, email, phone FROM public.customers WHERE customer_id=123;
-- Once proof of ownership is confirmed, approve the matching value(s):
INSERT INTO public.notification_verified_contacts(customer_id, channel, destination)
SELECT customer_id, 'EMAIL', lower(btrim(email))
FROM public.customers WHERE customer_id=123
ON CONFLICT (customer_id, channel) DO UPDATE SET destination=EXCLUDED.destination, verified_at=now();
INSERT INTO public.notification_verified_contacts(customer_id, channel, destination)
SELECT customer_id, 'SMS', phone
FROM public.customers WHERE customer_id=123
ON CONFLICT (customer_id, channel) DO UPDATE SET destination=EXCLUDED.destination, verified_at=now();
```
Repeat only for the other eligible test account/channel. Use E.164 phone format such as +91 followed by the mobile number. For production add an actual email and phone verification flow, consent/preferences and contact-change revocation. The worker compares the authorization with the current customer contact, so a changed address/number is skipped unless newly verified. The test grant is not a substitute for proof of ownership.
4. Install the Java module and integrate the payment service
Copy src/main/java/com/bank/banking_app/notification into your existing src/main/java/com/bank/banking_app/notification. All six files are new full classes.
In your existing service/PaymentServiceImpl.java make these changes. Keep everything else in that class, including @Transactional, ledger and audit.
Add import:
```java
import com.bank.banking_app.notification.TransactionNotificationOutbox;
```
Add field:
```java
private final TransactionNotificationOutbox notificationOutbox;
```
Append a constructor dependency after AuditService auditService (don't introduce a second constructor):
```java
AuditService auditService,
TransactionNotificationOutbox notificationOutbox) {
    // keep all your existing constructor assignments
    this.notificationOutbox = notificationOutbox;
```
After ledger entries are flushed and auditService.logFundTransfer(...) has completed, BEFORE constructing/returning TransferResponse, add:
```java
notificationOutbox.enqueue(savedTransaction.getTransactionId());
```
Use the actual saved transaction variable in your class. Do not call the provider or Kafka directly in this method. If the payment rolls back, so does this insert. If the insert fails when notifications are enabled, the transfer must also roll back. The existing idempotent replay must return the stored transfer response without executing PaymentServiceImpl again. There is a unique transaction ID constraint to prevent duplicate outbox rows.
Update any existing unit test that directly constructs PaymentServiceImpl to supply a notificationOutbox mock as the additional argument. Do not delete your tests. Ensure all other APIs that move funds go through the same idempotent payment path.
5. Configuration and mock test
Append config/application-notification-settings.properties to src/main/resources/application.properties after reviewing any existing Kafka settings; don't replace your OTP or JWT properties. Preserve DB_PASSWORD, JWT_SECRET, OTP_HMAC_SECRET and the correct DB_URL in the terminal. Use the same terminal for tests and run:
```powershell
$env:KAFKA_BOOTSTRAP_SERVERS = "localhost:9092"
$env:NOTIFICATIONS_ENABLED = "true"
$env:NOTIFICATIONS_MODE = "mock"
$env:NOTIFICATION_EMAIL_ENABLED = "true"
$env:NOTIFICATION_SMS_ENABLED = "true"
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```
With the module enabled, first make a successful ₹25 simulated transfer from one approved test account to another. In pgAdmin:
```sql
SELECT event_id, transaction_id, capture_mode, created_at, published_at
FROM public.notification_outbox ORDER BY created_at DESC LIMIT 10;
SELECT delivery_id, event_id, direction, channel, status, attempts, last_result
FROM public.notification_deliveries ORDER BY delivery_id DESC LIMIT 20;
```
Expected one published row and four MOCK_SENT delivery jobs (if both channels were enabled and both contacts authorized). If a contact isn't verified, its job is SKIPPED. Verify the existing financial ledger is balanced. Check Kafka with:
```powershell
docker exec mitra-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic transaction-success-topic --from-beginning --timeout-ms 10000
```
Only an opaque event ID is published, not names, emails, phones, amounts or JWTs. This means the consumer needs access to the same database in this monolithic architecture.
6. Brevo transactional email (HTTPS, recommended for Render)
Create your own Brevo account at https://www.brevo.com/. Open senders/domains settings and verify a sender you own, preferably an authenticated domain with SPF/DKIM/DMARC configured as required by the provider. Enable transactional email. In API key settings generate a key; copy it privately (not SMTP key). Use the provider's transactional email log to check accepted/delivered/bounced messages. API reference: https://developers.brevo.com/reference/send-transac-email
Set BREVO_API_KEY and BREVO_FROM as secret/private environment variables in your backend. Use HTTPS REST on port 443, not SMTP on ports blocked by Render Free. The current mail reset module uses SMTP and remains unchanged: if you also want OTP emails on Render through Brevo, adapt that existing PasswordResetMailService separately, retaining its async flow and token privacy.
For a real test ONLY after authorizing contacts and draining mock jobs, enable email and disable SMS:
```powershell
$env:NOTIFICATIONS_MODE = "real"
$env:NOTIFICATION_EMAIL_ENABLED = "true"
$env:NOTIFICATION_SMS_ENABLED = "false"
$env:BREVO_FROM = "your-verified-sender@example.com"
# Enter your API key privately without echo:
$cred = Get-Credential -UserName "brevo" -Message "Enter Brevo API key"
$env:BREVO_API_KEY = $cred.GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run
```
Replace the example sender with your provider-approved sender. Make a NEW synthetic transfer, check email inbox/spam, provider logs and ACCEPTED/other database status. ACCEPTED means provider accepted the request, not proof of delivery; use provider delivery logs.
7. Twilio SMS
Sign up at https://www.twilio.com/ and follow console setup. Twilio trial requires verified recipients and generally limits custom content and destinations. Its current SMS trial documentation says only verified US recipients and preset templates; do not expect a custom INR debit alert to arrive on a +91 number with that trial. Check your actual plan. For custom Indian alerts, use an appropriately enabled paid account and approved sender or messaging service and check Indian route/registration/template rules with the provider. Domestic SMS typically requires DLT company/sender/template registration. International routes have different rules; obtain the route applicable to your business, rather than bypassing registration. Pricing is per SMS segment and may include carrier, number and other charges. No paid purchases are required just to use mock mode.
Enable permitted India SMS routing/geo permissions and sender or messaging service for the intended test.
Copy Account SID and Auth Token or use a properly scoped provider credential in a future hardening pass. Use an authorized sender (TWILIO_FROM) OR messaging service (TWILIO_MESSAGING_SERVICE_SID). Match your exact approved message template; the example message may need to change before delivery.
Set the environment names below privately. Keep previously configured Brevo credentials if using both.
First send an allowed provider test message to your own verified number through the console.
Restart the backend in real mode and make a NEW synthetic transfer. Check database statuses and provider delivery logs.
```powershell
$env:NOTIFICATIONS_MODE = "real"
$env:NOTIFICATION_SMS_ENABLED = "true"
# Set to your actual own Account SID and provider-authorized sender (or service)
$env:TWILIO_ACCOUNT_SID = "your-account-sid"
$env:TWILIO_FROM = "your-approved-sender"
$cred = Get-Credential -UserName "twilio" -Message "Enter Twilio Auth Token"
$env:TWILIO_AUTH_TOKEN = $cred.GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run
```
Do not use placeholder SID/sender values. If using a messaging service, configure TWILIO_MESSAGING_SERVICE_SID instead; it takes precedence. For domestic India, the sender/template must match provider and regulatory approvals. Keep messages short; the sample uses INR instead of the rupee symbol to reduce Unicode segmentation.
8. Retry and recovery tests
Stop Kafka, make a NEW synthetic transfer, check one unpublished outbox record. Restart Kafka: it should publish and create jobs. A Kafka ACK followed by a DB crash can cause duplicate Kafka records, but the unique delivery constraint prevents duplicate jobs.
Repeat an existing payment idempotency key: no additional financial transaction or outbox event.
Re-publish a known event ID (local development only) to transaction-success-topic; jobs must remain unique.
Stop notification delivery temporarily. A provider HTTP 429 is retried with capped delay and max five total attempts. Other definite HTTP client errors are FAILED. Connection timeouts, uncertain 5xx, lost workers, and missing provider IDs are UNKNOWN; they require reviewing provider activity before manually scheduling a retry. This avoids blind duplicate sends, but is not a guarantee of exactly-once delivery. A provider can accept a request then fail before our database records the response. Do not mark accepted as delivered. Integrate signed provider callbacks and reconcile for a real service.
Kafka consumer exceptions are retried and then routed to notification-dlt. Check via docker exec mitra-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic notification-dlt --from-beginning --timeout-ms 10000 . Restart/fix database availability before selectively replaying valid original event IDs; the consumer deduplicates. Provider failures are tracked separately in delivery rows, not automatically republished into the DLT. If an unpublished outbox backlog grows, investigate the broker/credentials and recover before Kafka retention expires.
Failed or insufficient balance transfers should produce no success event; a failure alert is a separate future feature.
9. Render
Local Kafka at localhost:9092 cannot be reached by your Render instance. For a deployed demonstration, use an externally reachable managed Kafka broker or a properly secured hosted broker, with TLS/authentication, ACLs and durable storage. Aiven announced its free Kafka tier retirement on 16 Jan 2027, so do not build long-term deployment around it. There is no guaranteed always-on free Kafka/SMS/Render combination. Render free web apps can sleep, delaying workers, and block SMTP 25/465/587. Use the HTTPS email/SMS APIs, not your laptop Kafka address. Do not publicly expose a plaintext broker.
Create transaction-success-topic and notification-dlt in the hosted broker console. Set KAFKA_BOOTSTRAP_SERVERS, KAFKA_SECURITY_PROTOCOL=SASL_SSL (if provider uses SASL), KAFKA_SASL_MECHANISM and KAFKA_SASL_JAAS_CONFIG according to your provider (uncomment the optional config lines). If provider uses TLS/mTLS, follow its certificate/truststore requirements rather than copy SASL settings. Keep credentials in Render Environment. Back up, migrate and review Render's actual development DB before enabling module. Start in mock mode. After testing, configure real channels and credentials. Do not enable notifications in production without approved contacts, templates and security/compliance review.
10. Verification limits
All six Java source files were syntax-parsed with Java 21. The existing full Maven project, PostgreSQL runtime, Docker daemon, Kafka broker and email/SMS accounts were not exercised in this environment; no end-to-end results are claimed. Validate dependencies and Spring Kafka error-handler integration using the actual Maven project. The module is an educational proof of concept, not a production banking platform. Actual banking systems need independent security/compliance reviews, resilient infrastructure and delivery reconciliation, contact verification, rate/budget controls, retention policy, observability and integration/concurrency tests. Mock mode may log no individual delivery details; inspect the PostgreSQL status records instead.
