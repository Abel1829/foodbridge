-- Evidence: does PostgreSQL itself refuse invalid data?
-- Topic: schema constraints created by Flyway V1__init.sql.
-- Each test prints its name and what should happen. Errors are expected for tests marked REFUSED;
-- psql carries on after an error. Test data is removed at the end.

\echo
\echo === SETUP: one donor, two receivers, one donation ===
INSERT INTO users (full_name, email, password_hash, role) VALUES
  ('Test Donor',      'test-donor@example.com',  'x', 'DONOR'),
  ('Test Receiver A', 'test-recv-a@example.com', 'x', 'RECEIVER'),
  ('Test Receiver B', 'test-recv-b@example.com', 'x', 'RECEIVER');

INSERT INTO food_donations (donor_id, category_id, title, quantity, unit, pickup_address, available_until)
SELECT id, 1, 'Test bread', 10, 'loaves', 'Test street 1', now() + interval '1 day'
FROM users WHERE email = 'test-donor@example.com';

\echo
\echo === TEST quantity-must-be-positive: REFUSED by ck_donations_quantity ===
INSERT INTO food_donations (donor_id, category_id, title, quantity, unit, pickup_address, available_until)
SELECT id, 1, 'Bad quantity', 0, 'loaves', 'Test street 1', now() + interval '1 day'
FROM users WHERE email = 'test-donor@example.com';

\echo
\echo === TEST donation-status-must-be-known: REFUSED by ck_donations_status ===
UPDATE food_donations SET status = 'BANANA' WHERE title = 'Test bread';

\echo
\echo === TEST email-must-be-lowercase: REFUSED by ck_users_email_lc ===
INSERT INTO users (full_name, email, password_hash, role) VALUES ('Bad', 'UPPER@EXAMPLE.COM', 'x', 'DONOR');

\echo
\echo === TEST email-must-be-unique: REFUSED by uq_users_email ===
INSERT INTO users (full_name, email, password_hash, role) VALUES ('Dup', 'test-donor@example.com', 'x', 'DONOR');

\echo
\echo === SETUP: both receivers request the same donation ===
INSERT INTO donation_requests (donation_id, receiver_id)
SELECT d.id, u.id FROM food_donations d, users u
WHERE d.title = 'Test bread' AND u.email IN ('test-recv-a@example.com', 'test-recv-b@example.com');

\echo
\echo === TEST receiver-cannot-request-twice: REFUSED by one_live_request_per_receiver ===
INSERT INTO donation_requests (donation_id, receiver_id)
SELECT d.id, u.id FROM food_donations d, users u
WHERE d.title = 'Test bread' AND u.email = 'test-recv-a@example.com';

\echo
\echo === TEST first-approval-allowed: ALLOWED, expect UPDATE 1 ===
UPDATE donation_requests SET status = 'APPROVED'
WHERE receiver_id = (SELECT id FROM users WHERE email = 'test-recv-a@example.com');

\echo
\echo === TEST second-approval-refused (KEY TEST): REFUSED by one_approval_per_donation ===
UPDATE donation_requests SET status = 'APPROVED'
WHERE receiver_id = (SELECT id FROM users WHERE email = 'test-recv-b@example.com');

\echo
\echo === TEST donor-with-donations-cannot-be-deleted: REFUSED by food_donations_donor_id_fkey ===
DELETE FROM users WHERE email = 'test-donor@example.com';

\echo
\echo === FINAL STATE: expect receiver A APPROVED, receiver B PENDING ===
SELECT u.email, r.status FROM donation_requests r JOIN users u ON u.id = r.receiver_id ORDER BY u.email;

\echo
\echo === CLEANUP (order matters because of foreign keys) ===
DELETE FROM donation_requests WHERE donation_id IN (SELECT id FROM food_donations WHERE title = 'Test bread');
DELETE FROM food_donations WHERE title = 'Test bread';
DELETE FROM users WHERE email LIKE 'test-%@example.com';
