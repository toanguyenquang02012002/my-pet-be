package com.mypet.server.feature.room.viewmodel;

public record CreateRoomViewModel(
        String roomId,
        String webSocketUrl
) {
}
