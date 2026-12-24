import ComposeApp
import Foundation

/// Lets the shared Kotlin code call yt-dlp through Python.
final class PythonEngine: VideoEngine {
    func download(link: String, folder: String, onStatus: @escaping (String) -> Void) -> String {
        let storage = URL.applicationSupportDirectory
        try? FileManager.default.createDirectory(at: storage, withIntermediateDirectories: true)

        let status = StatusBox(onStatus)
        let context = Unmanaged.passUnretained(status).toOpaque()
        let answer = withExtendedLifetime(status) {
            python_download(Bundle.main.bundlePath, storage.path, link, folder, { text, context in
                guard let text, let context else { return }
                Unmanaged<StatusBox>.fromOpaque(context).takeUnretainedValue().send(String(cString: text))
            }, context)
        }
        guard let answer else { return "The downloader stopped unexpectedly." }
        defer { free(answer) }
        return String(cString: answer)
    }
}

private final class StatusBox {
    let send: (String) -> Void
    init(_ send: @escaping (String) -> Void) { self.send = send }
}
