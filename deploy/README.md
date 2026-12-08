# Host Practice Lab for your group

Friends visit one HTTPS address, choose **Continue with GitHub**, and open either practice track. The server uses the permanent GitHub account ID to keep Java drafts, submissions and SQL attempts separate. Both tracks resume across devices. Sessions last one day. Restarting the app signs users out and preserves saved work.

The following steps are for the person setting up the site.

## 1. Give the site an address

Create one Ubuntu 24.04 VM in your Oracle Cloud home region. Select an **Always Free** eligible Ampere A1 shape, for example 1 OCPU and 6 GB RAM with a 50 GB boot volume, within your account's remaining allowance. Capacity varies by region and Oracle may reclaim idle instances. [Oracle Always Free limits](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm)

1. In the Oracle Console open **Compute → Instances → Create instance**. Name it `mockprac`, select the Ubuntu image and A1 shape above, choose a **public subnet**, and enable **Assign a public IPv4 address**. If this is your first network, the **Create VCN with Internet Connectivity** wizard can create the public subnet and its internet route. [Oracle instance guide](https://docs.oracle.com/en-us/iaas/Content/Compute/Tasks/launchinginstance.htm)
2. Under **Add SSH keys**, generate a key pair and download the **private key** to your computer. Click **Create**. When the instance shows **Running**, copy its **public IPv4 address**.
3. In the public subnet's **Security List → Ingress Rules**, add two stateful TCP rules from `0.0.0.0/0`, one for destination port `80` and one for `443`. SSH uses port `22`; restrict SSH to your own public IP with `/32` where practical. The app itself listens on loopback port 8765.
4. At your DNS provider, create an **A record** for your chosen hostname pointing to the VM's public IPv4 address. If you need a free hostname, register an available subdomain with [Duck DNS](https://www.duckdns.org/) and set its IPv4 address to the VM's. Use the same hostname throughout this guide. On your PC, run `nslookup practice.example.org` with your hostname and check that the answer contains the VM's IP.

## 2. Register the GitHub login

In GitHub, open **Settings → Developer settings → OAuth Apps → New OAuth App**. Use your actual hostname in these two fields.

| Field | Example |
|---|---|
| Homepage URL | `https://practice.example.org` |
| Authorization callback URL | `https://practice.example.org/auth/callback` |

Register the app and generate a client secret. You will enter the client ID and secret on the VM. Friends only need their own GitHub accounts. [GitHub OAuth documentation](https://docs.github.com/en/apps/oauth-apps/building-oauth-apps/authorizing-oauth-apps)

## 3. Prepare the VM

On your Windows PC, open PowerShell. Replace the example key path and IP in this command. Ubuntu images use the login name `ubuntu`.

```powershell
ssh -i "$env:USERPROFILE\Downloads\mockprac.key" ubuntu@203.0.113.10
```

Once the prompt starts with `ubuntu@`, run the following commands **on the VM**. Use a fresh clone for the first installation. If you've already cloned the project, use that folder at `~/MockPrac`. A private repository requires GitHub read access on the VM or an uploaded project ZIP.

```sh
sudo apt update
sudo apt install -y git openjdk-17-jdk-headless podman uidmap slirp4netns fuse-overlayfs caddy
sudo loginctl enable-linger "$(id -un)"
git clone https://github.com/HaarisHuda/MockPrac.git ~/MockPrac
cd ~/MockPrac
mkdir -p build
javac -encoding UTF-8 -sourcepath src -d build src/PracticeServer.java
podman build -f deploy/Judge.Containerfile -t localhost/mockprac-judge:1 .
```

Run the build as the same ordinary user who will run Practice Lab. Each hosted Java or SQL submission runs in a fresh network-disabled container. SQL jobs receive the selected fixtures through standard input and use the bundled HSQLDB driver. When updating an existing installation, rebuild this image and restart the service.

Check that `podman info --format '{{.Host.CgroupControllers}}'` lists `cpu`, `memory` and `pids`. If a controller is missing on this VM, run `sudo systemctl edit user@.service`, add the lines below, then reboot the VM and reconnect. [Rootless resource limits](https://github.com/containers/podman/blob/main/troubleshooting.md) · [Podman run options](https://docs.podman.io/en/latest/markdown/podman-run.1.html)

```ini
[Service]
Delegate=cpu cpuset io memory pids
```

On a fresh Oracle Ubuntu platform image, also allow web traffic through the VM's own firewall. Keep the existing SSH and Oracle platform rules. [Oracle Ubuntu firewall guide](https://docs.oracle.com/en-us/iaas/Content/developer/apache-on-ubuntu/01oci-ubuntu-apache-summary.htm)

```sh
sudo iptables -C INPUT -p tcp -m multiport --dports 80,443 -j ACCEPT || sudo iptables -I INPUT -p tcp -m multiport --dports 80,443 -j ACCEPT
sudo netfilter-persistent save
```

Before proceeding, test the actual isolated Java runner on the VM from the Git checkout.

```sh
cd ~/MockPrac
javac -encoding UTF-8 -sourcepath src -d build scripts/VerifyHosted.java
java -Djdk.httpclient.allowRestrictedHeaders=host -cp build VerifyHosted --runner
```

Look for the line ending in **logout passed**. The test checks two disposable accounts and runs reference Java and HSQLDB submissions inside Podman.

## 4. Start the site

Create a private settings file in your home directory.

```sh
mkdir -p ~/.config/systemd/user
touch ~/.config/mockprac.env
chmod 600 ~/.config/mockprac.env
nano ~/.config/mockprac.env
```

Enter these three settings with your real values and save the file. Use the same hostname as in GitHub, with no trailing slash.

```text
PUBLIC_ORIGIN=https://practice.example.org
GITHUB_CLIENT_ID=your-client-id
GITHUB_CLIENT_SECRET=your-client-secret
```

Start Practice Lab as your user.

```sh
cp deploy/mockprac.service ~/.config/systemd/user/
systemctl --user daemon-reload
systemctl --user enable --now mockprac
systemctl --user is-active mockprac
```

Look for **active**. On a fresh VM, run `sudo nano /etc/caddy/Caddyfile` and replace the default example with the following block, using your hostname. In nano, press **Ctrl+O**, **Enter**, then **Ctrl+X** to save and exit. On a VM already serving other websites, add this block to the existing file.

```caddyfile
practice.example.org {
    reverse_proxy 127.0.0.1:8765
}
```

```sh
sudo systemctl enable --now caddy
sudo caddy validate --config /etc/caddy/Caddyfile
sudo systemctl reload caddy
```

Open the HTTPS URL in a private browser window and sign in. Run samples for one Java problem and one SQL question. Save a draft, sign out, and sign back in to check it. A GitHub callback error usually means the registered callback address and `PUBLIC_ORIGIN` differ. If Java reports the runner is unavailable, check the image with `podman image exists localhost/mockprac-judge:1` as the service user and verify cgroup delegation. For app startup messages, use `journalctl --user -u mockprac -n 50`.

## Updates and backups

Back up `~/MockPrac/data/` to retain all account progress. Keep backups and the private settings file out of Git. To update, install the newer project files, repeat the Java and Podman build commands from step 3, and run `systemctl --user restart mockprac`. Keep the existing data directory.
