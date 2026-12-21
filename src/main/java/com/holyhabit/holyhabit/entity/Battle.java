package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "battles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class Battle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "monster_id", nullable = false)
    private Monster monster;

    // null = 아직 싸우는 중
    @Enumerated(EnumType.STRING)
    private BattleResult result;

    // 진행 상태 (BattleState JSON) — 카드를 고를 때마다 저장, 앱이 꺼져도 여기서 이어함
    // null = 카드 방식 이전의 예전 배틀 (이어하기·보상 대상 아님)
    @Column(name = "state_json", columnDefinition = "TEXT")
    private String stateJson;

    // false = 아직 보상 미수령, true = 마지막 확인 버튼 눌러서 보상 수령 완료
    @Column(nullable = false)
    @Builder.Default
    private boolean rewardsClaimed = false;

    // 배틀한 캐릭터와 그때 스탯 — 이어하기 화면과 보상 지급에 사용
    // (FK 없이 id만 저장: 캐릭터를 삭제해도 배틀 기록이 막히지 않도록. 이전 배틀은 null)
    private Long characterStatId;
    private Integer playerMaxHp;
    private Integer playerAtk;
    private Integer playerDef;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() { this.createdAt = LocalDateTime.now(); }

    public void claimRewards() { this.rewardsClaimed = true; }

    public void saveProgress(String stateJson, BattleResult result) {
        this.stateJson = stateJson;
        this.result = result;
    }
}
