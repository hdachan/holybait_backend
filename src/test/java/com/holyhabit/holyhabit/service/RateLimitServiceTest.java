package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.RateLimitBlock;
import com.holyhabit.holyhabit.repository.AppSettingRepository;
import com.holyhabit.holyhabit.repository.RateLimitBlockRepository;
import com.holyhabit.holyhabit.repository.UserRepository;
import com.holyhabit.holyhabit.service.RateLimitService.Bucket;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RateLimitServiceTest {

    private RateLimitBlockRepository blocks = mock(RateLimitBlockRepository.class);
    private RateLimitService svc = new RateLimitService(blocks, mock(AppSettingRepository.class),
            mock(UserRepository.class), mock(AdminLogService.class));

    @Test
    void 기준까지는_DB에_아무것도_안_쓰고_넘으면_한_창에_1줄만() {
        when(blocks.save(any())).thenAnswer(i -> {
            RateLimitBlock b = i.getArgument(0);
            return RateLimitBlock.builder().id(57L).bucket(b.getBucket()).build();
        });
        for (int i = 0; i < 20; i++) assertTrue(svc.hit(Bucket.LOGIN, null, "1.2.3.4", "/auth/login", 1000));
        verify(blocks, never()).save(any());

        for (int i = 0; i < 100; i++) assertFalse(svc.hit(Bucket.LOGIN, null, "1.2.3.4", "/auth/login", 2000));
        ArgumentCaptor<RateLimitBlock> saved = ArgumentCaptor.forClass(RateLimitBlock.class);
        verify(blocks, times(1)).save(saved.capture());
        assertEquals("1.2.3.4", saved.getValue().getIp());      // 로그인 전이라 IP 남김
        assertEquals(21, saved.getValue().getHitCount());

        svc.flush(1000 + RateLimitService.WINDOW_MS);             // 1분 끝 → 최종 횟수로 1번 고침
        verify(blocks, times(1)).updateHits(eq(57L), eq(120), any());
        assertEquals(0, svc.windowCount());
    }

    @Test
    void 로그인한_사람은_IP를_안_남기고_사람마다_따로_셈() {
        when(blocks.save(any())).thenAnswer(i -> i.getArgument(0));
        for (int i = 0; i < 300; i++) assertTrue(svc.hit(Bucket.ALL, 12L, "1.2.3.4", "/x", 1000));
        assertTrue(svc.hit(Bucket.ALL, 13L, "1.2.3.4", "/x", 1000));  // 다른 계정은 따로
        assertFalse(svc.hit(Bucket.ALL, 12L, "1.2.3.4", "/x", 1000));
        ArgumentCaptor<RateLimitBlock> saved = ArgumentCaptor.forClass(RateLimitBlock.class);
        verify(blocks).save(saved.capture());
        assertNull(saved.getValue().getIp());
        assertEquals(12L, saved.getValue().getUserId());
        assertTrue(svc.hit(Bucket.ALL, 12L, "1.2.3.4", "/x", 1000 + RateLimitService.WINDOW_MS)); // 다음 1분
    }

    @Test
    void 기준은_최소값_아래로_못_바꿈() {
        assertThrows(IllegalArgumentException.class,
                () -> svc.update(1L, new RateLimitService.Update(null, null, 10, null), "ip"));
    }
}
