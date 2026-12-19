# RVH Edu Platform Foundation 061

## Initial IP-address deployment path

- Added a controlled Ubuntu VPS deployment guide for using the VPS public static IPv4 before purchasing a domain.
- Added an HTTP bootstrap Nginx site that serves ACME HTTP-01 challenges only and does not expose API routes over plaintext HTTP.
- Added an HTTPS reverse-proxy template that redirects HTTP to HTTPS, proxies to the loopback-only API, and uses the IP-address certificate and private key.
- Documented Let's Encrypt IP-address certificate requirements: Certbot 5.4+, the `shortlived` profile, approximately six-day certificate lifetime, and mandatory automated renewal.
- Documented restricted firewall exposure (80/443 only), loopback-only PostgreSQL/API ports, Root Admin bootstrap handling, and Android Central API URL configuration.
- Added an IP-deployment static regression checker.
- Bumped backend package version from 0.1.1 to 0.1.2. Android app version remains unchanged.

## Verification limits

Static deployment checks and archive validation can be run in this environment. No VPS was accessed, no secrets were generated or stored, no certificate was issued, no Docker containers were started, and no server was deployed. The IP deployment guide is a controlled test procedure, not a production-readiness declaration.
