#!/usr/bin/env python3
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
server = root / 'server'
checks = []
def check(label, condition):
    checks.append((label, bool(condition)))

readme = (server / 'deploy/README-IP-DEPLOYMENT.md').read_text()
http = (server / 'deploy/nginx/rvh-http.conf').read_text()
https = (server / 'deploy/nginx/rvh-https.conf.template').read_text()
compose = (server / 'compose.yaml').read_text()
check('IP deployment requires VPS public static IPv4', 'public IPv4' in readme and 'static/reserved' in readme)
check('plaintext HTTP bootstrap serves ACME only', 'acme-challenge' in http and 'return 404' in http and 'proxy_pass' not in http)
check('HTTPS config redirects HTTP application traffic', 'return 308 https://' in https)
check('HTTPS config proxies only to loopback API', 'proxy_pass http://127.0.0.1:8080' in https)
check('TLS config requires certificate and private key', 'fullchain.pem' in https and 'privkey.pem' in https)
check('TLS protocols are modern', 'ssl_protocols TLSv1.2 TLSv1.3' in https)
check('IP certificate short-lived profile documented', '--preferred-profile shortlived' in readme and 'six days' in readme)
check('Certbot minimum version documented', '5.4 or newer' in readme)
check('certificate renewal automation is mandatory', 'mandatory' in readme and 'certbot renew --dry-run' in readme)
check('public firewall ports are restricted to 80 and 443', 'TCP 80' in readme and 'TCP 443' in readme and '5432' in readme and '8080' in readme)
check('no plaintext API credential workaround permitted', 'Do not enter credentials into `http://PUBLIC_IP`' in readme and 'self-signed certificate' in readme)
check('Android base URL uses HTTPS IP', 'https://YOUR_VPS_PUBLIC_IPV4' in readme)
check('API and database remain loopback-bound in Compose', '127.0.0.1:8080:8080' in compose and '127.0.0.1:5432:5432' in compose)
check('root bootstrap secret stays server-side', 'Never send the bootstrap secret to the Android app' in readme)

for label, passed in checks:
    print(f"{'PASS' if passed else 'FAIL'}: {label}")
print(f'{sum(p for _, p in checks)}/{len(checks)} passed')
sys.exit(0 if all(p for _, p in checks) else 1)
