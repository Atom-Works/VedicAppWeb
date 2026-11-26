# Deploying VedicAppWeb to chatx.co.in (free AWS tier)

One-time setup. After this, re-deploying a new version is just steps 7-8.

## 0. Before you start

- EC2 instance: launch a `t3.micro` (free tier), **Ubuntu 22.04**, with a security group
  allowing inbound TCP 22 (SSH), 80 (HTTP), 443 (HTTPS).
- Point your domain at it: in your DNS provider for `chatx.co.in`, add an **A record**
  for `chatx.co.in` and another for `www.chatx.co.in`, both pointing at the EC2 instance's
  **Elastic IP** (attach an Elastic IP to the instance first — a plain public IP changes on
  reboot and would break the domain).
- Wait for DNS to propagate (`nslookup chatx.co.in` should show the EC2 IP) before step 5.

## 1. Install Docker on the EC2 instance

SSH in, then:

```
sudo apt-get update
sudo apt-get install -y docker.io docker-compose-v2
sudo usermod -aG docker $USER
# log out and back in so the group change takes effect
```

## 2. Build the jar on your dev machine (this PC, not EC2)

The build needs the sibling `F:\VedicApp` Android repo on disk to pull in the `:engine`
module, which EC2 won't have — so build here and ship the jar, not the source.

```
cd /f/VedicAppWeb
JAVA_HOME="F:/AndroidStudio/JDK17" ./gradlew.bat bootJar
```

This produces `build/libs/vedic-web-0.1.0.jar`.

## 3. Copy the jar and deploy/ folder to EC2

```
scp build/libs/vedic-web-0.1.0.jar ubuntu@<ec2-ip>:~/vedic/vedic-web.jar
scp -r deploy/* ubuntu@<ec2-ip>:~/vedic/
```

(`~/vedic/` is just a folder name — create it first with `ssh ubuntu@<ec2-ip> mkdir -p ~/vedic`.)

## 4. Fill in real secrets

On the EC2 box:

```
cd ~/vedic
cp .env.example .env
nano .env   # fill in MYSQL_ROOT_PASSWORD, DB_PASSWORD, ADMIN_BOOTSTRAP_PASSWORD, etc.
```

## 5. First boot — get the HTTPS certificate

Certbot needs port 80 answering *before* it can issue a cert, so start with the
bootstrap (HTTP-only) nginx config:

```
cp nginx-bootstrap.conf nginx.conf.active
mv nginx.conf nginx.conf.full       # stash the HTTPS one for step 6
mv nginx.conf.active nginx.conf
docker compose up -d mysql app nginx
docker compose run --rm certbot certonly --webroot -w /var/www/certbot \
  -d chatx.co.in -d www.chatx.co.in --email you@example.com --agree-tos --non-interactive
```

## 6. Switch to HTTPS

```
mv nginx.conf nginx.conf.bootstrap
mv nginx.conf.full nginx.conf
docker compose restart nginx
docker compose up -d certbot   # keeps the cert auto-renewing every 12h check
```

Visit `https://chatx.co.in/admin/login` — sign in with the `ADMIN_BOOTSTRAP_USERNAME`/
`ADMIN_BOOTSTRAP_PASSWORD` you set in `.env`.

## 7. Shipping a new version later

```
# on this PC
cd /f/VedicAppWeb && JAVA_HOME="F:/AndroidStudio/JDK17" ./gradlew.bat bootJar
scp build/libs/vedic-web-0.1.0.jar ubuntu@<ec2-ip>:~/vedic/vedic-web.jar

# on EC2
cd ~/vedic && docker compose up -d --build app
```

## 8. Optional: connecting Purohits/Bookings to Firestore

Get a service account JSON from Firebase console → Project settings → Service accounts
→ Generate new private key. On EC2:

```
docker cp service-account.json <app-container-id>:/firebase/service-account.json
```

Then set `FIREBASE_CREDENTIALS_PATH=/firebase/service-account.json` in `.env` and
`docker compose up -d app`.

## Notes

- MySQL data lives in the `mysql_data` Docker volume — it survives container restarts
  and rebuilds. Back it up with `docker compose exec mysql mysqldump ...` if you care
  about the data (it currently only holds sync/user/message/feature-flag rows, nothing
  from the app's local Room database).
- Everything here is free-tier: `t3.micro` EC2 (750 hrs/month free for 12 months),
  MySQL running inside the same instance (no RDS bill ever), Let's Encrypt (free
  forever). After the 12-month EC2 free tier ends, the instance itself starts billing
  at normal `t3.micro` rates (roughly $7-8/month) unless you move to always-free
  `t2.micro`/`t3.micro` in regions that still offer it, or a different free-forever host.
