# My Pet: Client-Server Communication and Realtime Messaging

Tài liệu này dựa trên 3 project hiện có:

- macOS app: `/Users/nguyentoan/Desktop/my-pet`
- iOS app: `/Users/nguyentoan/Desktop/my-pet-mobile`
- Spring Boot server: `/Users/nguyentoan/Desktop/my-pet-server`

## 1. Luồng giao tiếp hiện tại

Hiện tại hệ thống có 2 kênh chính:

| Kênh | Endpoint | Dùng cho |
| --- | --- | --- |
| REST | `GET /api/health` | Kiểm tra server sống và số room đang có |
| REST | `POST /api/rooms` | Tạo room signaling |
| WebSocket text | `/ws/signaling` | Relay message WebRTC/signaling dạng JSON |
| WebSocket binary/text | `/ws/stream/{roomId}?role=...&clientId=...` | Mac gửi JPEG frame binary, iPhone nhận frame; server gửi text `viewer_count` về publisher |

### macOS app

File chính:

- `/Users/nguyentoan/Desktop/my-pet/my-pet/Features/Stream/Config/StreamEnvironment.swift`
- `/Users/nguyentoan/Desktop/my-pet/my-pet/Features/Stream/Services/StreamService.swift`
- `/Users/nguyentoan/Desktop/my-pet/my-pet/Features/Stream/Services/StreamBroadcastService.swift`

Luồng:

1. `StreamService` dùng `ScreenCaptureKit` để capture màn hình.
2. Mỗi frame được encode JPEG trong `StreamBroadcastService`.
3. Mac mở WebSocket tới:

```text
ws://<server-host>:8080/ws/stream/<roomId>?role=publisher&clientId=mac
```

4. Mac gửi frame bằng `URLSessionWebSocketTask.send(.data(data))`.
5. Mac nhận text từ server, hiện tại chỉ parse:

```json
{
  "type": "viewer_count",
  "count": 1
}
```

### iOS app

File chính:

- `/Users/nguyentoan/Desktop/my-pet-mobile/my-pet-mobile/Features/Stream/Config/StreamEnvironment.swift`
- `/Users/nguyentoan/Desktop/my-pet-mobile/my-pet-mobile/Features/Stream/Services/StreamSubscriberService.swift`
- `/Users/nguyentoan/Desktop/my-pet-mobile/my-pet-mobile/Features/Stream/ViewModels/StreamViewerViewModel.swift`
- `/Users/nguyentoan/Desktop/my-pet-mobile/my-pet-mobile/Features/Stream/Views/StreamViewerView.swift`

Luồng:

1. User nhập `serverURL` và `roomId`.
2. iPhone mở WebSocket tới:

```text
ws://<server-host>:8080/ws/stream/<roomId>?role=subscriber&clientId=iphone
```

3. Khi nhận `.data`, app convert `Data` thành `UIImage` và render live frame.
4. Khi nhận `.string`, app hiện tại chỉ đưa text vào status. Chưa có chat protocol rõ ràng.

### Spring Boot server

File chính:

- `/Users/nguyentoan/Desktop/my-pet-server/src/main/java/com/mypet/server/config/WebSocketConfig.java`
- `/Users/nguyentoan/Desktop/my-pet-server/src/main/java/com/mypet/server/controller/RoomController.java`
- `/Users/nguyentoan/Desktop/my-pet-server/src/main/java/com/mypet/server/websocket/StreamRelayWebSocketHandler.java`
- `/Users/nguyentoan/Desktop/my-pet-server/src/main/java/com/mypet/server/service/StreamRelayService.java`
- `/Users/nguyentoan/Desktop/my-pet-server/src/main/java/com/mypet/server/websocket/SignalingWebSocketHandler.java`
- `/Users/nguyentoan/Desktop/my-pet-server/src/main/java/com/mypet/server/service/RoomService.java`

Luồng stream:

1. `WebSocketConfig` đăng ký:

```text
/ws/signaling
/ws/stream/{roomId}
```

2. `StreamRelayWebSocketHandler.afterConnectionEstablished` đọc `roomId` từ path và `role` từ query.
3. Role hợp lệ:

```text
publisher
subscriber
```

4. Publisher gửi binary JPEG frame.
5. `StreamRelayService.broadcastFromPublisher` chỉ forward binary frame tới subscriber cùng room.
6. Khi subscriber join/leave, server gửi `viewer_count` text về publisher.

## 2. Có nên thêm realtime chat vào kênh stream hiện tại không?

Không nên nhét chat vào binary stream socket hiện tại nếu muốn phát triển lâu dài.

Lý do:

- `/ws/stream/{roomId}` đang là kênh tải frame liên tục, throughput cao.
- Chat cần message history, ack/read state, typing, auth, moderation, retry.
- Nếu trộn chat và video frame trong cùng socket, client phải phân luồng kỹ hơn, dễ nghẽn khi stream nhiều frame.
- Server hiện tại `StreamRelayWebSocketHandler` kế thừa `BinaryWebSocketHandler`, thiết kế chính là relay frame.

Khuyến nghị: tạo WebSocket riêng cho realtime room messaging:

```text
/ws/chat/{roomId}?clientId=<id>&role=<mac|mobile>
```

Giữ `/ws/stream/{roomId}` cho video frame.

## 3. Chat realtime nên thiết kế như nào

### Message contract đề xuất

Client gửi:

```json
{
  "type": "chat_message",
  "clientMessageId": "ios-1710000000-001",
  "text": "Hello",
  "sentAt": "2026-06-13T10:30:00Z"
}
```

Server broadcast:

```json
{
  "type": "chat_message",
  "roomId": "dev",
  "messageId": "server-generated-id",
  "fromClientId": "iphone",
  "fromRole": "mobile",
  "text": "Hello",
  "sentAt": "2026-06-13T10:30:00Z"
}
```

Typing:

```json
{
  "type": "typing",
  "isTyping": true
}
```

Server broadcast typing:

```json
{
  "type": "typing",
  "roomId": "dev",
  "fromClientId": "iphone",
  "fromRole": "mobile",
  "isTyping": true
}
```

Ack cho sender:

```json
{
  "type": "message_ack",
  "clientMessageId": "ios-1710000000-001",
  "messageId": "server-generated-id"
}
```

Error:

```json
{
  "type": "error",
  "code": "invalid_message",
  "message": "text is required"
}
```

### Server-side structure đề xuất

Thêm các file mới:

```text
src/main/java/com/mypet/server/model/ChatClient.java
src/main/java/com/mypet/server/model/ChatMessage.java
src/main/java/com/mypet/server/service/ChatRoomService.java
src/main/java/com/mypet/server/websocket/ChatWebSocketHandler.java
src/main/java/com/mypet/server/viewmodel/ChatInboundMessage.java
src/main/java/com/mypet/server/viewmodel/ChatOutboundMessage.java
```

Đăng ký endpoint trong `WebSocketConfig`:

```java
registry.addHandler(chatWebSocketHandler, "/ws/chat/{roomId}")
        .setAllowedOriginPatterns(allowedOrigins);
```

`ChatRoomService` nên quản lý:

- `Map<String, Map<String, ChatClient>> rooms`
- `Map<String, ChatClient> clientsBySessionId`
- optional `Map<String, List<ChatMessage>> recentMessagesByRoom` để giữ 50-100 message gần nhất trong RAM

Với production thật, nên lưu chat vào database thay vì RAM:

- PostgreSQL cho message history.
- Redis Pub/Sub nếu scale nhiều instance server.
- Message table tối thiểu: `id`, `room_id`, `sender_id`, `sender_role`, `text`, `created_at`, `client_message_id`.

### iOS-side structure đề xuất

Thêm feature:

```text
my-pet-mobile/Features/Chat/Models/ChatMessage.swift
my-pet-mobile/Features/Chat/Services/ChatWebSocketService.swift
my-pet-mobile/Features/Chat/ViewModels/ChatViewModel.swift
my-pet-mobile/Features/Chat/Views/ChatView.swift
```

`StreamEnvironment` nên có thêm URL:

```swift
var chatWebSocketURL: URL {
    var components = URLComponents(url: serverBaseURL, resolvingAgainstBaseURL: false)!
    components.scheme = components.scheme == "https" ? "wss" : "ws"
    components.path = "/ws/chat/\(roomId)"
    components.queryItems = [
        URLQueryItem(name: "role", value: "mobile"),
        URLQueryItem(name: "clientId", value: clientId)
    ]
    return components.url!
}
```

`ChatWebSocketService` nên:

- mở socket riêng bằng `URLSession.shared.webSocketTask(with:)`
- có `receiveLoop`
- decode `.string` bằng `JSONDecoder`
- send chat bằng `.string(json)`
- reconnect khi mất mạng nếu user vẫn đang ở room
- expose callback `onMessage`, `onTyping`, `onAck`, `onDisconnect`

### macOS-side structure đề xuất

Nếu muốn pet trên Mac cũng chat realtime với iPhone, thêm feature tương tự:

```text
my-pet/Features/Chat/Models/ChatMessage.swift
my-pet/Features/Chat/Services/ChatWebSocketService.swift
my-pet/Features/Chat/ViewModels/ChatViewModel.swift
```

Mac connect:

```text
ws://<server-host>:8080/ws/chat/<roomId>?role=mac&clientId=mac
```

## 4. Setup local

### 4.1 Chạy server

```bash
cd /Users/nguyentoan/Desktop/my-pet-server
./gradlew bootRun
```

Server chạy ở:

```text
http://localhost:8080
```

Kiểm tra:

```bash
curl http://localhost:8080/api/health
```

Kết quả mong đợi:

```json
{
  "status": "ok",
  "rooms": 0
}
```

### 4.2 Chạy macOS publisher

Trong `/Users/nguyentoan/Desktop/my-pet`:

```bash
swift run MyPets
```

Nếu iPhone thật cùng Wi-Fi cần kết nối vào Mac, set server URL là IP LAN của Mac:

```bash
defaults write com.nqt.my-pet MYPET_STREAM_ENV dev
defaults write com.nqt.my-pet MYPET_STREAM_SERVER_URL http://<mac-lan-ip>:8080
defaults write com.nqt.my-pet MYPET_STREAM_ROOM_ID dev
```

Lấy IP LAN của Mac:

```bash
ipconfig getifaddr en0
```

Nếu dùng Ethernet có thể là:

```bash
ipconfig getifaddr en1
```

### 4.3 Chạy iOS subscriber

Mở project:

```text
/Users/nguyentoan/Desktop/my-pet-mobile/my-pet-mobile.xcodeproj
```

Trong app iOS nhập:

```text
Server: http://<mac-lan-ip>:8080
Room: dev
```

Nếu chạy iOS Simulator cùng máy với server:

```text
Server: http://localhost:8080
Room: dev
```

Nếu chạy iPhone thật:

```text
Server: http://<mac-lan-ip>:8080
Room: dev
```

Lưu ý:

- iPhone và Mac phải cùng mạng Wi-Fi/LAN.
- Server Spring Boot phải listen ở port `8080`.
- Firewall macOS cần cho phép inbound connection tới Java/port `8080`.
- Với HTTP/WS không TLS trên iOS, nếu bị App Transport Security chặn thì cần cấu hình `NSAppTransportSecurity` cho dev hoặc dùng HTTPS/WSS ở production.

## 5. Production checklist

Trước khi release chat realtime:

- Dùng `wss://` thay vì `ws://`.
- Thêm authentication, ví dụ JWT trong query hoặc header/subprotocol.
- Không tin `clientId` từ client nếu có login; server nên lấy user từ token.
- Validate độ dài text, ví dụ tối đa 2.000 ký tự.
- Rate limit message và typing event.
- Lưu message vào database.
- Thêm pagination REST endpoint cho history:

```text
GET /api/rooms/{roomId}/messages?before=<messageId>&limit=50
```

- Nếu deploy nhiều server instance, dùng Redis Pub/Sub hoặc message broker để broadcast cross-instance.
- Thêm ping/pong hoặc heartbeat app-level để phát hiện connection chết.

## 6. Thứ tự triển khai khuyến nghị

1. Thêm `/ws/chat/{roomId}` trên server, chưa cần database, lưu history trong RAM.
2. Thêm iOS `ChatWebSocketService`, render list message đơn giản.
3. Thêm macOS `ChatWebSocketService` hoặc gắn vào bubble chat hiện tại.
4. Thêm typing event.
5. Thêm ack và retry pending message trên client.
6. Thêm database history.
7. Thêm auth, rate limit, WSS cho production.

