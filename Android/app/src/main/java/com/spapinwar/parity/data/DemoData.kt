package com.spapinwar.parity.data

import java.time.Instant

/**
 * Sample server shown in demo mode (Play review, screenshots, trying the app without a server).
 * Same data as the iOS DemoDataService. Sizes are in KiB, as the Unraid API reports them.
 */
object DemoData {
    private const val TB8 = 7_814_026_532.0 // 8 TB disk, KiB
    private const val TB12 = 11_718_885_324.0 // 12 TB disk, KiB
    private const val TB18 = 17_578_328_012.0 // 18 TB disk, KiB
    private const val TB2 = 1_953_514_552.0 // 2 TB NVMe, KiB

    private fun disk(name: String, size: Double, used: Double, temp: Double?, device: String, type: String, fs: String? = "xfs") =
        Disk(
            name = name,
            size = FlexibleString.of(size),
            status = "DISK_OK",
            temp = temp,
            device = device,
            fsType = fs,
            type = type,
            fsSize = if (fs == null) null else size,
            fsFree = if (fs == null) null else size * (1 - used),
            fsUsed = if (fs == null) null else size * used,
        )

    val dashboard: DashboardData
        get() {
            val dataDisks = listOf(
                disk("disk1", TB12, used = 0.86, temp = 34.0, device = "sdc", type = "DATA"),
                disk("disk2", TB12, used = 0.79, temp = 35.0, device = "sdd", type = "DATA"),
                disk("disk3", TB8, used = 0.71, temp = 37.0, device = "sde", type = "DATA"),
                disk("disk4", TB8, used = 0.64, temp = 46.0, device = "sdf", type = "DATA"),
                disk("disk5", TB8, used = 0.22, temp = 33.0, device = "sdg", type = "DATA"),
            )
            val parity = disk("parity", TB18, used = 0.0, temp = 36.0, device = "sdb", type = "PARITY", fs = null)
            val total = dataDisks.sumOf { it.fsSize ?: 0.0 }
            val used = dataDisks.sumOf { it.fsUsed ?: 0.0 }

            return DashboardData(
                info = SystemInfo(
                    time = Instant.now().toString(),
                    os = OSInfo(
                        platform = "linux", distro = "Unraid OS", release = "7.2.0",
                        uptime = FlexibleString.of((23 * 86_400 + 4 * 3_600 + 720).toDouble()),
                        hostname = "tower", kernel = "6.12.24-Unraid",
                    ),
                    cpu = CPUInfo(manufacturer = "Intel", brand = "Intel Core i5-13500", cores = 14, threads = 20, speed = 2.5),
                    baseboard = Baseboard(manufacturer = "ASRock", model = "B760M Pro RS", version = "1.0", memMax = 192.0, memSlots = 4.0),
                    devices = Devices(
                        network = listOf(
                            NetworkInterface(
                                iface = "eth0", model = "I226-V", vendor = "Intel", mac = "a8:a1:59:00:00:01",
                                virtual = false, speed = "2500 Mb/s", dhcp = false,
                            ),
                        ),
                    ),
                    versions = Versions(CoreVersions(unraid = "7.2.0", api = "4.25.0", kernel = "6.12.24-Unraid")),
                ),
                metrics = Metrics(
                    cpu = CPUMetrics(percentTotal = 23.0),
                    memory = MemoryMetrics(
                        total = FlexibleString.of(68_719_476_736.0),
                        used = FlexibleString.of(26_113_401_159.0),
                        free = FlexibleString.of(42_606_075_577.0),
                        available = FlexibleString.of(42_606_075_577.0),
                        percentTotal = 38.0,
                    ),
                ),
                array = ArrayInfo(
                    state = "STARTED",
                    capacity = ArrayCapacity(
                        kilobytes = DiskCapacity(total = total, used = used, free = total - used),
                        disks = DiskCapacity(
                            total = (dataDisks.size + 1).toDouble(),
                            used = (dataDisks.size + 1).toDouble(),
                            free = 0.0,
                        ),
                    ),
                    disks = listOf(parity) + dataDisks,
                    caches = listOf(disk("cache", TB2, used = 0.41, temp = 42.0, device = "nvme0n1", type = "CACHE", fs = "btrfs")),
                    boot = Disk(
                        name = "flash", size = FlexibleString.of(31_266_648.0), status = "DISK_OK", temp = null,
                        device = "sda", fsType = "vfat", type = "FLASH",
                        fsSize = 31_266_648.0, fsFree = 30_118_400.0, fsUsed = 1_148_248.0,
                    ),
                ),
                docker = DockerInfo(dockerContainers),
                shares = listOf(
                    Share("media", null, 26_400_000_000.0, 9_870_000_000.0, "Movies, TV and music"),
                    Share("photos", null, 2_150_000_000.0, 9_870_000_000.0, "Immich library"),
                    Share("backups", null, 1_320_000_000.0, 9_870_000_000.0, "Duplicati and Time Machine"),
                    Share("appdata", null, 412_000_000.0, 1_152_000_000.0, "Container data"),
                    Share("domains", null, 268_000_000.0, 1_152_000_000.0, "VM disks"),
                    Share("isos", null, 54_000_000.0, 9_870_000_000.0, "Install images"),
                ),
                vars = Vars(name = "Tower", version = "7.2.0"),
                registration = Registration(type = "Pro", state = "VALID"),
            )
        }

    val dockerContainers: List<DockerContainer>
        get() {
            val created = FlexibleString.of((System.currentTimeMillis() / 1000 - 40 * 86_400).toDouble())
            fun container(name: String, image: String, running: Boolean, status: String) = DockerContainer(
                id = "demo-$name", names = listOf("/$name"), image = image,
                state = if (running) "RUNNING" else "EXITED", status = status,
                autoStart = running, ports = null, created = created,
            )
            return listOf(
                container("plex", "plexinc/pms-docker:latest", true, "Up 12 days"),
                container("immich", "ghcr.io/immich-app/immich-server:release", true, "Up 12 days"),
                container("nextcloud", "lscr.io/linuxserver/nextcloud:latest", true, "Up 12 days"),
                container("home-assistant", "ghcr.io/home-assistant/home-assistant:stable", true, "Up 3 days"),
                container("sonarr", "lscr.io/linuxserver/sonarr:latest", true, "Up 3 days"),
                container("tautulli", "lscr.io/linuxserver/tautulli:latest", false, "Exited (0) 2 hours ago"),
                container("radarr", "lscr.io/linuxserver/radarr:latest", true, "Up 3 days"),
                container("adguard-home", "adguard/adguardhome:latest", true, "Up 12 days"),
                container("nginx-proxy-manager", "jc21/nginx-proxy-manager:latest", true, "Up 12 days"),
                container("duplicati", "lscr.io/linuxserver/duplicati:latest", false, "Exited (0) 6 hours ago"),
            )
        }

    val virtualMachines: List<VirtualMachine> = listOf(
        VirtualMachine("5f3c9a1e-0b2d-4c8e-9a71-2d6e1f0c3b11", "Home Assistant OS", "RUNNING"),
        VirtualMachine("8a2d4e6f-1c3b-4d5e-8f70-9a1b2c3d4e52", "Ubuntu Server 24.04", "RUNNING"),
        VirtualMachine("c1e2d3f4-5a6b-4c7d-8e9f-0a1b2c3d4e63", "Windows 11", "SHUTOFF"),
        VirtualMachine("d4c3b2a1-6f5e-4d7c-9b8a-1f2e3d4c5b74", "pfSense Lab", "SHUTOFF"),
    )

    val notifications: NotificationPayload
        get() {
            fun note(id: String, title: String, subject: String, description: String, importance: String, type: String, time: String) =
                UnraidNotification(
                    id = id, title = title, subject = subject, description = description, importance = importance,
                    type = type, link = null, timestamp = null, formattedTimestamp = time,
                )
            return NotificationPayload(
                overview = NotificationOverview(
                    unread = NotificationCounts(info = 2, warning = 1, alert = 1, total = 4),
                    archive = NotificationCounts(info = 12, warning = 2, alert = 1, total = 15),
                ),
                list = listOf(
                    note("demo-note-1", "Disk 4 temperature", "Warning [TOWER] - disk 4 is running warm", "WDC WD80EFZZ (sdf) reached 46 °C. Check airflow around the drive cage.", "WARNING", "UNREAD", "12 min ago"),
                    note("demo-note-2", "Parity check finished", "Notice [TOWER] - parity check finished (0 errors)", "Duration: 14 hr 22 min. Average speed: 231.4 MB/s.", "INFO", "UNREAD", "2 hr ago"),
                    note("demo-note-3", "Docker updates", "Notice [TOWER] - docker updates available", "Updates are available for immich and nextcloud.", "INFO", "UNREAD", "Today, 09:12"),
                    note("demo-note-4", "UPS on battery", "Alert [TOWER] - running on battery power", "Power was restored after 38 seconds. Battery at 97%.", "ALERT", "UNREAD", "Yesterday"),
                    note("demo-note-5", "Array health report", "Notice [TOWER] - array health report [PASS]", "Array has 6 disks, all with no errors.", "INFO", "ARCHIVE", "Mon"),
                    note("demo-note-6", "Disk 2 SMART", "Alert [TOWER] - disk2 reallocated sectors [OK]", "Reallocated sector count returned to normal.", "ALERT", "ARCHIVE", "Last week"),
                ),
            )
        }
}
