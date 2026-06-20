# My Pet Server

Spring Boot backend for My Pet WebRTC signaling.

This server does not carry screen video. It only lets the Mac app and iPhone app exchange WebRTC signaling messages:

- `offer`
- `answer`
- `ice-candidate`
- `hangup`

## Run

```bash
./gradlew bootRun
```

Server starts on `http://localhost:8080`.

Run with explicit environment:

```bash
SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun
SPRING_PROFILES_ACTIVE=prod PORT=8080 MYPET_ALLOWED_ORIGINS='https://your-domain.com' java -jar build/libs/my-pet-server-0.0.1-SNAPSHOT.jar
```

For iPhone on the same Wi-Fi, use the Mac LAN IP:

```text
ws://<mac-lan-ip>:8080/ws/signaling
```

## Architecture

The backend is split in a Spring-friendly MVVM-like structure:

```text
src/main/java/com/mypet/server
├── config        # Spring/WebSocket wiring
├── controller    # REST endpoints for health and room creation
├── model         # Runtime domain objects
├── service       # Business state and room/peer management
├── viewmodel     # Request/response DTOs sent to Mac/iPhone
└── websocket     # WebSocket transport only
```

Responsibilities:

- `model/RoomClient`: server-side peer state.
- `viewmodel/*`: JSON contract for REST and WebSocket messages.
- `service/RoomService`: owns rooms, clients, peer lookup, join/leave.
- `websocket/SignalingWebSocketHandler`: parses messages and relays through `RoomService`.
- `controller/RoomController`: simple REST checks and room creation.

When debugging:

- Room join/leave bug: start in `RoomService`.
- Wrong JSON format: check `viewmodel`.
- WebSocket connection/message routing bug: check `SignalingWebSocketHandler`.
- HTTP health/create-room bug: check `RoomController`.

## REST

Create a room:

```bash
curl -X POST http://localhost:8080/api/rooms
```

Health:

```bash
curl http://localhost:8080/api/health
```

## Stream Relay

Mac app connects as publisher and publishes JPEG frames to:

```text
ws://<server-host>:8080/ws/stream/<roomId>?role=publisher&clientId=mac
```

iPhone app connects as subscriber and receives binary JPEG frames from:

```text
ws://<server-host>:8080/ws/stream/<roomId>?role=subscriber&clientId=<iphone-id>
```

The server only accepts binary frame messages from `role=publisher`. It broadcasts those frames only to peers with `role=subscriber` in the same room.

Default local room for the Mac app is:

```text
dev
```

Native iOS subscriber sample:

```text
docs/ios/MyPetStreamSubscriber.swift
```

## LiveKit Dev Stack

The next live-video path uses LiveKit for WebRTC/H.264 media and keeps this Spring app as the control plane for session state and access tokens.

Start the local SFU and TURN server:

```bash
docker compose -f docker-compose.livekit.yml up
```

Defaults:

```text
LiveKit URL: ws://localhost:7880
API key: devkey
API secret: devsecret
TURN: localhost:3478
```

Create a live session:

```bash
curl -X POST http://localhost:8080/api/lives \
  -H 'Content-Type: application/json' \
  -d '{"title":"My Pet Live","hostUserId":"mac-host"}'
```

Start as the Mac host and receive a publisher token:

```bash
curl -X POST http://localhost:8080/api/lives/<live-id>/start \
  -H 'Content-Type: application/json' \
  -d '{"hostUserId":"mac-host"}'
```

Join as a mobile viewer and receive a subscriber token:

```bash
curl -X POST http://localhost:8080/api/lives/<live-id>/join \
  -H 'Content-Type: application/json' \
  -d '{"userId":"iphone-1","role":"VIEWER"}'
```

End the live session:

```bash
curl -X POST http://localhost:8080/api/lives/<live-id>/end \
  -H 'Content-Type: application/json' \
  -d '{"hostUserId":"mac-host"}'
```

Current implementation stores live sessions in memory. Replace `LiveSessionService` storage with a database repository when persistence is needed; the REST contract can stay stable.

## WebSocket Protocol

Endpoint:

```text
/ws/signaling
```

Create and join a room as the Mac publisher:

```json
{
  "type": "create",
  "role": "mac"
}
```

Join an existing signaling room as the iPhone viewer:

```json
{
  "type": "join",
  "roomId": "123456",
  "role": "mobile"
}
```

Relay WebRTC offer/answer/ICE:

```json
{
  "type": "offer",
  "payload": {
    "sdp": "...",
    "type": "offer"
  }
}
```

```json
{
  "type": "answer",
  "payload": {
    "sdp": "...",
    "type": "answer"
  }
}
```

```json
{
  "type": "ice-candidate",
  "payload": {
    "candidate": "...",
    "sdpMid": "0",
    "sdpMLineIndex": 0
  }
}
```

Messages are relayed to other clients in the same room with:

```json
{
  "type": "offer",
  "roomId": "123456",
  "fromClientId": "...",
  "fromRole": "mac",
  "payload": {}
}
```
# my-pet-be
