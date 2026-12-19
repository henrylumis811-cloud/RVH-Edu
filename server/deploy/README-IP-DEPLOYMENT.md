# RVH Edu Central — initial VPS deployment by public IP

This is the initial controlled-test path when no domain has been purchased. Use the VPS **public IPv4 address**, not the phone's address, a private LAN address, or a location-derived address. The IP should be static/reserved with the VPS provider. If it changes, the certificate and Android API URL must be updated.

## Security model

- PostgreSQL remains bound to `127.0.0.1:5432` and must never be opened in the VPS firewall.
- The API remains bound to `127.0.0.1:8080`; Nginx is the only public entry point.
- Public inbound ports: TCP 80 (certificate HTTP-01 challenge and HTTP-to-HTTPS redirect) and TCP 443 (API over HTTPS). Keep SSH restricted to the owner's access where practical.
- Do not enter credentials into `http://PUBLIC_IP`. The API is only for use at `https://PUBLIC_IP` after a trusted certificate is installed.
- Do not deploy real learner records, accept payments, or treat this foundation as production-ready. See `../README.md` for remaining controls.

## 1. Prepare the backend

On the Ubuntu VPS, install Docker Engine with the Compose plugin and Nginx. Upload the repository or a reviewed source release. From the repository root:

```sh
cd server
cp deploy/env.example .env
openssl rand -hex 32   # generate POSTGRES_PASSWORD
openssl rand -hex 32   # generate a separate ROOT_BOOTSTRAP_SECRET
nano .env
```

Set `POSTGRES_PASSWORD` and `DATABASE_URL` to use the same database password. Set `ROOT_BOOTSTRAP_SECRET` to the separate generated secret. Do not paste either secret into chat, GitHub source, or Android. Keep `CORS_ORIGINS` empty until the trusted web-console origin is known; native Android clients do not need browser CORS permission. Lock down the file with `chmod 600 .env`.

Before starting containers, run the read-only deployment preflight with the exact static public IPv4 from the VPS provider:

```sh
chmod 600 .env
python3 deploy/preflight-ip.py --public-ip YOUR_VPS_PUBLIC_IPV4
```

The preflight checks the public IPv4 format, `.env` permissions, secret strength/separation, database URL consistency, production listener settings, optional email configuration and Docker Compose validity. It does not print secret values, start services, change firewall rules or modify deployment files. Fix every reported failure before continuing.

Start only the private API/database stack:

```sh
docker compose up -d --build
docker compose ps
curl --fail http://127.0.0.1:8080/health/live
curl --fail http://127.0.0.1:8080/health/ready
```

Check `docker compose logs --tail=100 api` and confirm migrations completed. Do not publish ports 5432 or 8080 in the VPS firewall.

## 2. Configure Nginx for certificate validation

Determine the VPS public IPv4 from the VPS provider control panel. Confirm it is static/reserved. On the VPS:

```sh
sudo mkdir -p /var/www/certbot
sudo cp deploy/nginx/rvh-http.conf /etc/nginx/sites-available/rvh-edu
sudo ln -sfn /etc/nginx/sites-available/rvh-edu /etc/nginx/sites-enabled/rvh-edu
sudo nginx -t
sudo systemctl reload nginx
```

Ensure inbound TCP 80 is allowed. The bootstrap site serves only ACME challenge files and returns 404 for other HTTP requests; it does not expose the API without TLS.

## 3. Obtain a trusted IP-address certificate

Let's Encrypt now issues IP-address certificates, but they are short-lived (about 160 hours / 6 days). Use Certbot **5.4 or newer**, which supports IP-address certificates and the `shortlived` profile. The HTTP-01 challenge requires public inbound TCP 80 to reach this Nginx site.

```sh
sudo certbot certonly \
  --webroot --webroot-path /var/www/certbot \
  --preferred-profile shortlived \
  --ip-address YOUR_VPS_PUBLIC_IPV4
```

Replace `YOUR_VPS_PUBLIC_IPV4` with the exact public IPv4. Do not use the literal placeholder. If issuance fails, stop and diagnose the challenge; do not switch Android to cleartext HTTP or install a self-signed certificate as a workaround.

## 4. Enable HTTPS reverse proxy

Replace every `__RVH_PUBLIC_IPV4__` in the template with the exact public IPv4, then install it:

```sh
sed 's/__RVH_PUBLIC_IPV4__/YOUR_VPS_PUBLIC_IPV4/g' \
  deploy/nginx/rvh-https.conf.template \
  | sudo tee /etc/nginx/sites-available/rvh-edu >/dev/null
sudo nginx -t
sudo systemctl reload nginx
```

Confirm these from a separate network/device:

```sh
curl --fail https://YOUR_VPS_PUBLIC_IPV4/health/live
curl --fail https://YOUR_VPS_PUBLIC_IPV4/health/ready
curl --fail https://YOUR_VPS_PUBLIC_IPV4/api/v1
```

The TLS certificate must validate without `-k` or other verification bypasses. HTTP application requests should redirect to HTTPS. PostgreSQL and API ports must remain unreachable from the public Internet. Nginx overwrites the forwarded-client-IP header with the peer address it actually observed; do not change this to trust a client-supplied forwarding chain.

## 5. Automate renewal

An IP certificate expires in roughly six days, so unattended renewal is mandatory. First verify the installed Certbot supports the IP-address `shortlived` profile and that `sudo certbot renew --dry-run` succeeds. Configure the host's Certbot systemd timer (or an equivalent reliable scheduler) to run renewal at least twice daily, with jitter/backoff, and reload Nginx only after a successful renewal. Example deploy hook:

```sh
sudo install -d -m 0755 /etc/letsencrypt/renewal-hooks/deploy
printf '#!/bin/sh\nsystemctl reload nginx\n' | sudo tee /etc/letsencrypt/renewal-hooks/deploy/reload-nginx >/dev/null
sudo chmod 0755 /etc/letsencrypt/renewal-hooks/deploy/reload-nginx
systemctl list-timers | grep -i certbot
```

Do not assume the timer is active merely because Certbot is installed. Confirm it is enabled, inspect its logs, and perform a successful dry-run renewal before relying on it. The exact Certbot installation method determines timer naming and renewal behavior.

## 6. Connect RVH Admin

In the Central API URL field, enter:

```text
https://YOUR_VPS_PUBLIC_IPV4
```

Do not add `/api/v1` unless the app's API client specifically requests a base path. Test sign-in only after the HTTPS health checks pass and the Root Admin has been provisioned using the documented one-time bootstrap procedure. Never send the bootstrap secret to the Android app.

## IP-first limitations

- The VPS public IP must remain stable. A changed IP requires a new certificate and updated app configuration.
- IP certificates are short-lived; renewal automation is a hard requirement, not an optional convenience.
- A domain can be added later without changing the backend's internal API address or database. DNS and certificate configuration will change at the reverse-proxy edge.
- This VPS is currently a controlled development/test environment. Complete tenant isolation, backup/restore drills, monitoring, rate-limit tuning, dependency scanning and load testing before production school data or payments.

## 0. Read-only VPS inventory (run before installing or changing anything)

Before the first deployment, collect a baseline from the VPS. From the repository root, run:

```sh
bash server/deploy/vps-inventory.sh
```

This reports the OS, architecture, RAM, free root-disk space, availability of Docker/Compose/Nginx/Certbot/UFW, firewall status and listening sockets. It does **not** read `.env`, print secrets, install packages, change firewall rules, start containers, or modify services. Review all warnings before proceeding. In particular, a 1 GiB VPS is a constrained controlled-test host; do not add monitoring/database services on the same machine without measuring memory and disk use. If the inventory shows a listener on `5432` or `8080`, inspect its bind address and resolve any public exposure before continuing.

Save the output privately as a deployment baseline. Redact the public IP and any unrelated service details before sharing it. Do not share passwords, private keys, `.env` contents, or bootstrap secrets.
