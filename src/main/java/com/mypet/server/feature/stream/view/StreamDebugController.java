package com.mypet.server.feature.stream.view;

import com.mypet.server.feature.stream.service.StreamRelayService;
import com.mypet.server.feature.stream.viewmodel.StreamStatsViewModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stream")
public class StreamDebugController {
    private final StreamRelayService streamRelayService;

    public StreamDebugController(StreamRelayService streamRelayService) {
        this.streamRelayService = streamRelayService;
    }

    @GetMapping("/rooms/{roomId}")
    public StreamStatsViewModel roomStats(@PathVariable String roomId) {
        return streamRelayService.stats(roomId);
    }
}
