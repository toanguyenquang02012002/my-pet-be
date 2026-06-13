package com.mypet.server.feature.room.view;

import com.mypet.server.feature.room.service.RoomService;
import com.mypet.server.feature.room.viewmodel.CreateRoomViewModel;
import com.mypet.server.feature.room.viewmodel.HealthViewModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class RoomController {
    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @GetMapping("/health")
    public HealthViewModel health() {
        return new HealthViewModel("ok", roomService.roomCount());
    }

    @PostMapping("/rooms")
    public CreateRoomViewModel createRoom() {
        String roomId = roomService.createRoomId();
        return new CreateRoomViewModel(roomId, "/ws/signaling");
    }
}
