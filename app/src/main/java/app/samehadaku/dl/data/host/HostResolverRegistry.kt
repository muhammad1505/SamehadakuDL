package app.samehadaku.dl.data.host

import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.HostResolveResult
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HostResolverRegistry @Inject constructor(
    private val pixeldrainResolver: PixeldrainResolver,
    private val mediafireResolver: MediafireResolver,
    private val gofileResolver: GofileResolver,
    private val acefileResolver: AcefileResolver,
    private val filedonResolver: FiledonResolver,
    private val kuramadriveResolver: KuramadriveResolver,
    private val megaResolver: MegaResolver,
    private val dropboxResolver: DropboxResolver,
    private val googleDriveResolver: GoogleDriveResolver,
    private val krakenfilesResolver: KrakenfilesResolver,
) {

    suspend fun resolve(host: Host, url: String): HostResolveResult = when (host) {
        Host.PIXELDRAIN -> pixeldrainResolver.resolve(url)
        Host.MEDIAFIRE -> mediafireResolver.resolve(url)
        Host.GOFILE -> gofileResolver.resolve(url)
        Host.ACEFILE -> acefileResolver.resolve(url)
        Host.FILEDON -> filedonResolver.resolve(url)
        Host.KDRIVE -> kuramadriveResolver.resolve(url, turbo = false)
        Host.KTURBO -> kuramadriveResolver.resolve(url, turbo = true)
        Host.MEGA -> megaResolver.resolve(url)
        Host.DROPBOX -> dropboxResolver.resolve(url)
        Host.GDRIVE -> googleDriveResolver.resolve(url)
        Host.KRAKENFILES -> krakenfilesResolver.resolve(url)
        // Both are listed by Kuramanime, but PikPak needs an account and Transfer.it
        // runs its whole page in MEGA's JavaScript client, so neither link can be
        // turned into a direct file URL from here.
        Host.PIKPAK,
        Host.TRANSFER,
        -> HostResolveResult.Failure(
            "${host.label} belum bisa diunduh dari aplikasi. Pilih server lain seperti " +
                "kDrive, kTurbo, Dropbox, MEGA, atau Pixeldrain.",
        )
    }
}
