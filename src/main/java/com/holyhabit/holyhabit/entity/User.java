package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String uuid;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String nickname;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Provider provider;

    @Column(name = "provider_id", nullable = false)
    private String providerId;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private UserStatus status;

    // 캐릭터 슬롯 수 (기본 4)
    @Column(nullable = false)
    @Builder.Default
    private int slotCount = 4;

    // 동의 완료 여부 (false면 동의 화면 표시)
    @Column(nullable = false)
    @Builder.Default
    private boolean consentCompleted = false;

    // 마케팅 수신 동의 (선택)
    @Column(nullable = false)
    @Builder.Default
    private boolean marketingAgreed = false;

    // 필수 동의(만 14세, 이용약관, 처리방침)를 한 때와 그때의 약관 버전 (NULL = 2026-12-14 전에 동의한 계정)
    @Column(name = "consent_at")
    private LocalDateTime consentAt;

    @Column(name = "consent_version", length = 20)
    private String consentVersion;

    // 키·몸무게 수집(선택)에 동의한 때. 값은 user_settings (NULL = 동의 안 함, 둘 다 지우면 동의도 취소)
    @Column(name = "body_consent_at")
    private LocalDateTime bodyConsentAt;

    // 첫 전직을 한 때 (null = 아직). 이 뒤부터 배틀에서 조각이 나오고 흔한 재료를 조각으로 바꿀 수 있음
    @Column(name = "first_evolved_at")
    private LocalDateTime firstEvolvedAt;

    // 누적 걸음수 (구역 입장 조건 등에 사용)
    @Column(name = "total_steps", nullable = false)
    @Builder.Default
    private Long totalSteps = 0L;

    private LocalDateTime lastLoginAt;
    private LocalDateTime deletedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    void prePersist() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) this.status = UserStatus.ACTIVE;
        if (this.slotCount == 0) this.slotCount = 4;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public void updateLastLogin() { this.lastLoginAt = LocalDateTime.now(); }

    // 한 계정 = 한 기기 (사용자 결정 2026-12-30): 로그인할 때마다 번호가 올라가고,
    // 토큰에 적힌 번호가 이것과 다르면 다른 기기에서 로그인한 것 → 401_005
    // NULL = 이 기능 전부터 로그인한 채 한 번도 다시 로그인 안 함 (검사 안 함)
    @Column(name = "session_no")
    private Integer sessionNo;

    public Integer getSessionNo() { return sessionNo; }

    public int newSession() {
        sessionNo = (sessionNo == null ? 0 : sessionNo) + 1;
        return sessionNo;
    }

    public void softDelete() {
        this.status = UserStatus.DELETED;
        this.deletedAt = LocalDateTime.now();
    }

    // 탈퇴 신청 뒤 30일 동안은 데이터를 그대로 둠 (그 안에 다시 로그인하면 복구)
    public static final int WITHDRAW_KEEP_DAYS = 30;

    // 30일이 지나 데이터까지 지운 계정인지 (구글 ID가 deleted-번호로 바뀜)
    public boolean isAnonymized() {
        return providerId != null && providerId.startsWith("deleted-");
    }

    // 탈퇴 신청만 하고 아직 30일이 안 지난 계정
    public boolean isWithdrawPending() {
        return status == UserStatus.DELETED && !isAnonymized();
    }

    // 30일 대기 중인 계정 되살리기
    public void restoreWithdrawal() {
        this.status = UserStatus.ACTIVE;
        this.deletedAt = null;
    }

    // 탈퇴 — 개인정보를 지우고 번호만 남김 (컬럼이 NOT NULL이라 빈 값 대신 표시용 값)
    // providerId를 바꾸므로 같은 구글 계정으로 다시 로그인하면 새 계정으로 가입됨
    public void anonymize() {
        softDelete();
        this.email = "deleted-" + this.id;
        this.nickname = "탈퇴한 사용자";
        this.providerId = "deleted-" + this.id;
        this.totalSteps = 0L;
        this.marketingAgreed = false;
        this.bodyConsentAt = null;
    }

    public void updateNickname(String nickname) { this.nickname = nickname; }

    // 로그인 없이 둘러보기 계정 (2026-12-28)
    public boolean isGuest() { return provider == Provider.GUEST; }

    // 게스트 계정에 구글을 붙임 → 같은 계정 그대로 일반 유저가 됨 (기록·코인 그대로)
    public void linkGoogle(String email, String providerId, String name) {
        this.provider = Provider.GOOGLE;
        this.providerId = providerId;
        this.email = email;
        if (GUEST_NICKNAME.equals(this.nickname) && name != null && !name.isBlank()) {
            this.nickname = name;
        }
    }

    public static final String GUEST_NICKNAME = "게스트";

    // 게스트 연결에서 "게스트 기록으로 계속"을 골랐을 때 기존 계정: 구글 연결만 떼어 냄 (데이터는 그대로, 관리자 검토 후 삭제)
    // 이 구글로 로그인하면 이제 게스트였던 계정이 열림
    // pairUserId = 이 구글을 가져간 계정 (관리자가 잘못 고른 걸 되돌릴 때 씀)
    public void detachGoogle(Long pairUserId) {
        this.providerId = "unlinked-" + this.id + "-to-" + pairUserId;
        this.email = "unlinked-" + this.id; // 이메일은 겹치면 안 돼서 (구글을 가져간 쪽이 이 이메일을 씀)
    }

    public boolean isUnlinked() {
        return providerId != null && providerId.startsWith("unlinked-");
    }

    // 게스트 연결에서 "기존 계정으로 들어가기"를 골랐을 때 남는 게스트: 어느 계정으로 갔는지 적어 둠
    public void markGuestLeft(Long pairUserId) {
        this.providerId = "guest-left-" + this.id + "-to-" + pairUserId;
    }

    public boolean isLeftGuest() {
        return providerId != null && providerId.startsWith("guest-left-");
    }

    // 짝 계정 번호 (구글 떨어짐·기존 계정으로 간 게스트만, 없으면 null)
    public Long pairUserId() {
        if (providerId == null) return null;
        int i = providerId.lastIndexOf("-to-");
        if (i < 0) return null;
        try { return Long.parseLong(providerId.substring(i + 4)); } catch (NumberFormatException e) { return null; }
    }

    // 관리자 사이트: 정지(BANNED) / 해제(ACTIVE). 탈퇴(DELETED)는 여기서 바꾸지 않음 (AdminUserService)
    public void changeStatusByAdmin(UserStatus status) { this.status = status; }

    public void markEvolved() {
        if (this.firstEvolvedAt == null) this.firstEvolvedAt = LocalDateTime.now();
    }

    public void expandSlot() {
        this.slotCount++;
    }

    // 동의 완료 처리
    public void completeConsent(boolean marketingAgreed, String version) {
        this.consentCompleted = true;
        this.consentAt = LocalDateTime.now();
        this.consentVersion = version;
        this.marketingAgreed = marketingAgreed;
    }

    // 키·몸무게 수집 동의 / 취소
    public void agreeBody() { if (bodyConsentAt == null) bodyConsentAt = LocalDateTime.now(); }
    public void withdrawBodyConsent() { this.bodyConsentAt = null; }

    // 마케팅 동의 업데이트
    public void updateMarketingAgreed(boolean marketingAgreed) {
        this.marketingAgreed = marketingAgreed;
    }

    // 누적 걸음수 증가 (걸음수 저장 시 증분만큼 호출)
    public void addTotalSteps(long delta) {
        if (delta <= 0) return;
        this.totalSteps += delta;
    }
}