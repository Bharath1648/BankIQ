# Authentication

## Customer registration

Send JSON to `POST /api/v1/auth/register`. A valid request returns HTTP 201 with a message, the new user ID, normalized email, and the CUSTOMER role. Registration creates the active user, customer profile, and success audit in one transaction. The audit stores IDs, event labels, a success flag, and a database-generated UTC timestamp. Registration leaves the optional audit IP field empty.

Both duplicate email and duplicate phone return the same HTTP 409 message. This avoids identifying the specific field in the response, although a caller who controls the other field may still infer that a value is registered. Rate limiting is required before public deployment.

Automated database-writing tests require an isolated MySQL schema. Registration currently issues no token. Login, admin provisioning, account creation, and KYC verification are separate workflows.
