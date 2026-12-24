#pragma once

typedef void (*StatusCallback)(const char *status, void *context);

/// Runs vidsave.py's download() and blocks until it is done.
/// `resources` is the app bundle, `storage` a folder that persists between launches.
/// Returns "OK" or a message for the user; the caller frees it.
char *python_download(const char *resources, const char *storage, const char *link,
                      const char *folder, StatusCallback on_status, void *context);
