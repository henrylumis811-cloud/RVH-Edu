# RVH Edu Platform Foundation 055

Version: 1.10.8 (versionCode 194)

## Encrypted offline learning-library backup and restore
- Added a user-initiated backup and restore flow from the Learning Library storage card.
- Backups package verified saved learning-resource versions and attachments, then encrypt the portable archive using a user password, PBKDF2-HMAC-SHA256 key derivation, a random salt, and AES-256-GCM authentication.
- Restore validates the archive format, workspace identity, path safety, file-count and size limits, attachment manifest sizes and SHA-256 digests; wrong passwords and damaged archives receive a bounded explanation.
- Restored plaintext is re-encrypted using the receiving device's Android Keystore cache key. Existing saved versions are never overwritten.
- The downloaded-resource index is updated only after restore reports successful commits.
- Backup password is not stored; forgotten passwords cannot be recovered. Backups are limited to 100 MB of uncompressed cache content.

## Validation limits
- Added static regression checks for encryption, identity isolation, archive limits, integrity checks, re-encryption and non-overwrite behavior.
- Android Gradle compilation and device-level SAF/restore testing were not performed in this environment.
