import Foundation
import SwiftUI
import UIKit

@MainActor
final class MyPetStreamSubscriber: ObservableObject {
    @Published private(set) var currentImage: UIImage?
    @Published private(set) var isConnected = false
    @Published private(set) var lastError: String?

    private var task: URLSessionWebSocketTask?

    func connect(serverBaseURL: URL, roomId: String) {
        disconnect()

        guard let url = subscriberURL(serverBaseURL: serverBaseURL, roomId: roomId) else {
            lastError = "Invalid stream URL"
            return
        }

        let nextTask = URLSession.shared.webSocketTask(with: url)
        task = nextTask
        nextTask.resume()
        isConnected = true
        receiveLoop(nextTask)
    }

    func disconnect() {
        task?.cancel(with: .goingAway, reason: nil)
        task = nil
        isConnected = false
    }

    private func receiveLoop(_ activeTask: URLSessionWebSocketTask) {
        activeTask.receive { [weak self, weak activeTask] result in
            guard let self,
                  let activeTask
            else { return }

            Task { @MainActor in
                guard self.task === activeTask else { return }

                switch result {
                case .success(.data(let data)):
                    self.currentImage = UIImage(data: data)
                    self.receiveLoop(activeTask)
                case .success(.string):
                    self.receiveLoop(activeTask)
                case .failure(let error):
                    self.lastError = error.localizedDescription
                    self.isConnected = false
                @unknown default:
                    self.receiveLoop(activeTask)
                }
            }
        }
    }

    private func subscriberURL(serverBaseURL: URL, roomId: String) -> URL? {
        var components = URLComponents(url: serverBaseURL, resolvingAgainstBaseURL: false)
        components?.scheme = serverBaseURL.scheme == "https" ? "wss" : "ws"
        components?.path = "/ws/stream/\(roomId)"
        components?.queryItems = [
            URLQueryItem(name: "role", value: "subscriber"),
            URLQueryItem(name: "clientId", value: UIDevice.current.identifierForVendor?.uuidString ?? "iphone")
        ]
        return components?.url
    }
}

struct MyPetStreamView: View {
    @StateObject private var subscriber = MyPetStreamSubscriber()

    let serverBaseURL: URL
    let roomId: String

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            if let image = subscriber.currentImage {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFit()
                    .ignoresSafeArea()
            } else {
                Text(subscriber.isConnected ? "Waiting for stream..." : "Disconnected")
                    .foregroundStyle(.white)
            }
        }
        .onAppear {
            subscriber.connect(serverBaseURL: serverBaseURL, roomId: roomId)
        }
        .onDisappear {
            subscriber.disconnect()
        }
    }
}
