package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.ErrorLog;
import com.holyhabit.holyhabit.repository.ErrorLogRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// 관리자 '에러' 메뉴: 같은 에러 묶기, 주소 숫자 묶기, 우리 코드 줄 찾기 (DB 없이)
class ErrorLogServiceTest {

    private final ErrorLogRepository repo = mock(ErrorLogRepository.class);
    private final ErrorLogService service = new ErrorLogService(repo, mock(AdminLogService.class));

    private RuntimeException boom() {
        return new RuntimeException("겉", new IllegalStateException("Connection is read-only"));
    }

    @Test
    void 처음_나면_새로_저장하고_원인과_우리_코드_줄을_남김() {
        when(repo.findByFingerprint(anyString())).thenReturn(Optional.empty());
        service.record(boom(), "GET", "/adventures/97/pick", 3L);

        ArgumentCaptor<ErrorLog> c = ArgumentCaptor.forClass(ErrorLog.class);
        verify(repo).save(c.capture());
        ErrorLog e = c.getValue();
        assertEquals("java.lang.IllegalStateException", e.getErrorType());
        assertEquals("Connection is read-only", e.getMessage());
        assertEquals("/adventures/{id}/pick", e.getPath());
        assertTrue(e.getLocation().startsWith("ErrorLogServiceTest.boom:"), e.getLocation());
        assertEquals(3L, e.getLastUserId());
        assertEquals(1, e.getCount());
        assertTrue(e.isNew());
    }

    @Test
    void 같은_에러는_한_줄에_횟수만_올림() {
        when(repo.findByFingerprint(anyString())).thenReturn(Optional.empty());
        service.record(boom(), "GET", "/adventures/1/pick", 3L);
        ArgumentCaptor<ErrorLog> c = ArgumentCaptor.forClass(ErrorLog.class);
        verify(repo).save(c.capture());
        ErrorLog saved = c.getValue();

        // 주소 숫자만 다른 같은 에러 → 같은 지문
        when(repo.findByFingerprint(saved.getFingerprint())).thenReturn(Optional.of(saved));
        service.record(boom(), "GET", "/adventures/2/pick", 5L);

        verify(repo, times(1)).save(any());
        assertEquals(2, saved.getCount());
        assertEquals(5L, saved.getLastUserId());
    }

    @Test
    void 확인함_뒤에_또_나면_다시_새_에러() throws Exception {
        when(repo.findByFingerprint(anyString())).thenReturn(Optional.empty());
        service.record(boom(), "GET", "/currencies", null);
        ArgumentCaptor<ErrorLog> c = ArgumentCaptor.forClass(ErrorLog.class);
        verify(repo).save(c.capture());
        ErrorLog e = c.getValue();

        e.check(java.time.LocalDateTime.now());
        assertFalse(e.isNew());
        Thread.sleep(5);
        e.hit("또", null, null, java.time.LocalDateTime.now());
        assertTrue(e.isNew());
    }
}
