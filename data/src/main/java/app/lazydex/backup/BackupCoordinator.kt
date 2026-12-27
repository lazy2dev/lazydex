package app.lazydex.backup

import kotlinx.coroutines.sync.Mutex

/**
 * Shared mutex serializing automatic backups with manual backup/restore/storage-clean operations.
 */
object BackupCoordinator {
    val mutex = Mutex()
}
