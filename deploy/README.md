# Putting Cloud Space on Oracle Cloud

The app, the database, the files and the backups all live on Oracle Cloud. Your computer only holds the code.

## 1. Create the VM

1. Sign up at [oracle.com/cloud/free](https://www.oracle.com/cloud/free/). Oracle asks for a bank card to check who
   you are. You can't change the home region later, so pick one close to you.
2. Create an SSH key on your computer, if you don't have one: `ssh-keygen -t ed25519`
3. In the Oracle console, open **Compute > Instances > Create instance**:
   - Image: **Ubuntu 24.04**
   - Shape: **VM.Standard.A1.Flex** with 2 OCPUs and 12 GB of memory. Check that it is marked *Always Free-eligible*,
     as Oracle changes these limits.
   - Networking: assign a public IPv4 address.
   - SSH keys: paste the content of `~/.ssh/id_ed25519.pub`. Never share the file without `.pub`.
4. Open the VM's subnet, then its security list, and add two ingress rules: source `0.0.0.0/0`, protocol TCP,
   destination ports `80` and `443`.

## 2. Get a web address

Create a free name at [duckdns.org](https://www.duckdns.org) and set its IP to the VM's public address.

## 3. Prepare the VM

Replace `VM_ADDRESS` and `YOUR_NAME`:

    scp -r deploy ubuntu@VM_ADDRESS:
    ssh ubuntu@VM_ADDRESS sudo bash deploy/setup-vm.sh YOUR_NAME.duckdns.org

This installs Java, PostgreSQL and Caddy, and creates a random database password that stays on the VM in
`/etc/cloud-space.env`.

## 4. Send the app

    deploy/deploy.sh ubuntu@VM_ADDRESS

Run it again after each change. It needs Docker on your computer, and stops if a test fails.

## 5. Create your account

Sign-up is closed by default. On the VM:

    sudo sed -i 's/^SIGNUP_OPEN=.*/SIGNUP_OPEN=true/' /etc/cloud-space.env && sudo systemctl restart cloud-space

Create your account at `https://YOUR_NAME.duckdns.org`, then close sign-up again:

    sudo sed -i 's/^SIGNUP_OPEN=.*/SIGNUP_OPEN=false/' /etc/cloud-space.env && sudo systemctl restart cloud-space

`DEFAULT_QUOTA` in the same file is the space a new account gets. Change it before you create the account.

## 6. Turn on daily backups

1. In the Oracle console, create a private bucket named `cloud-space-backup` under **Storage > Buckets**.
2. Under **Identity > Dynamic groups**, create `cloud-space-vm` with this rule, using the VM's OCID:
   `ANY {instance.id = 'VM_OCID'}`
3. Under **Identity > Policies**, in the root compartment, add these two statements. If the bucket is in another
   compartment, replace `tenancy` with `compartment NAME`.

       Allow dynamic-group cloud-space-vm to read buckets in tenancy
       Allow dynamic-group cloud-space-vm to manage objects in tenancy where target.bucket.name = 'cloud-space-backup'

4. On the VM, connect to the bucket (the namespace is on the bucket's page) and run a first backup:

       sudo rclone config create oracle oracleobjectstorage provider=instance_principal_auth \
           namespace=NAMESPACE compartment=COMPARTMENT_OCID region=REGION
       sudo sed -i 's#^BACKUP_REMOTE=.*#BACKUP_REMOTE=oracle:cloud-space-backup#' /etc/cloud-space.env
       sudo /opt/cloud-space/backup.sh
       sudo systemctl enable --now cloud-space-backup.timer

Database copies and deleted files are kept for 30 days. Free Object Storage is limited, so watch the bucket's size.

## Restoring a backup

On the VM, with `DATE` as year-month-day. This replaces the current data:

    sudo systemctl stop cloud-space
    sudo rclone copyto oracle:cloud-space-backup/database/DATE.dump /tmp/cloud.dump
    sudo cat /tmp/cloud.dump | sudo -u postgres pg_restore --clean --if-exists -d cloud
    sudo rclone copy oracle:cloud-space-backup/files /var/cloud/storage
    sudo chown -R cloud:cloud /var/cloud/storage
    sudo rm /tmp/cloud.dump
    sudo systemctl start cloud-space

For an older date, also copy the files deleted since then, from `deleted/`.

## When something is wrong

    sudo journalctl -u cloud-space -n 50        # the app
    sudo journalctl -u caddy -n 50              # HTTPS
    sudo journalctl -u cloud-space-backup -n 50 # backups
