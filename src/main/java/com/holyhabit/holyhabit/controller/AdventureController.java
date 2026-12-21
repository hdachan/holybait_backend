package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.entity.CharacterStat;
import com.holyhabit.holyhabit.controller.dto.*;
import com.holyhabit.holyhabit.entity.Stage;
import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.service.AdventureService;
import com.holyhabit.holyhabit.service.EvolutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/adventures")
@RequiredArgsConstructor
public class AdventureController {

    private final AdventureService adventureService;
    private final EvolutionService evolutionService;

    // 캐릭터 슬롯 수 조회
    @GetMapping("/slots")
    public ResponseEntity<Integer> getSlotCount(
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(
                adventureService.getSlotCount(u.getUserId()));
    }

    // 슬롯 확장 구매 (골드 소모)
    @PostMapping("/slots/expand")
    public ResponseEntity<SlotExpandResponse> expandSlot(
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(
                adventureService.expandSlot(u.getUserId()));
    }

    // 스테이지 목록
    @GetMapping("/stages")
    public ResponseEntity<List<Stage>> getStages(
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(adventureService.getStages());
    }

    // 내 모든 캐릭터
    @GetMapping("/characters")
    public ResponseEntity<List<CharacterStatResponse>> getMyCharacters(
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(
                adventureService.getAllStats(u.getUserId()).stream()
                        .map(CharacterStatResponse::new)
                        .toList());
    }

    // 현재 활성 캐릭터
    @GetMapping("/character")
    public ResponseEntity<CharacterStatResponse> getActiveCharacter(
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(
                new CharacterStatResponse(adventureService.getActiveStat(u.getUserId())));
    }

    // 캐릭터 변경
    @PostMapping("/character/select")
    public ResponseEntity<CharacterStatResponse> selectCharacter(
            @RequestParam Long statId,
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(
                new CharacterStatResponse(
                        adventureService.selectCharacter(u.getUserId(), statId)));
    }

    // 캐릭터 삭제 (마지막 1마리 삭제 불가)
    @DeleteMapping("/character/{statId}")
    public ResponseEntity<Void> deleteCharacter(
            @PathVariable Long statId,
            @AuthenticationPrincipal CustomUserDetails u) {
        adventureService.deleteCharacter(u.getUserId(), statId);
        return ResponseEntity.ok().build();
    }

    // 다시 돌리기 (materialId = 넣는 같은 캐릭터, 사라짐 / stat = ATK·DEF·HP)
    @PostMapping("/character/{statId}/reroll")
    public ResponseEntity<RerollResponse> reroll(
            @PathVariable Long statId,
            @RequestParam Long materialId,
            @RequestParam CharacterStat.Growth stat,
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(adventureService.reroll(u.getUserId(), statId, materialId, stat));
    }

    // 전직 창 (할 수 있는 전직, 필요한 조각, 가진 조각)
    @GetMapping("/character/{statId}/evolutions")
    public ResponseEntity<EvolutionResponse> getEvolutions(
            @PathVariable Long statId,
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(evolutionService.getEvolutions(u.getUserId(), statId));
    }

    // 전직하기 (characterId = 전직할 캐릭터 번호)
    @PostMapping("/character/{statId}/evolve")
    public ResponseEntity<CharacterStatResponse> evolve(
            @PathVariable Long statId,
            @RequestParam Long characterId,
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(evolutionService.evolve(u.getUserId(), statId, characterId));
    }

    // 끝내지 않은 배틀 (없으면 204)
    @GetMapping("/pending")
    public ResponseEntity<BattleResponse> getPendingBattle(
            @AuthenticationPrincipal CustomUserDetails u) {
        Optional<BattleResponse> pending =
                adventureService.getPendingBattle(u.getUserId());
        return pending.map(ResponseEntity::ok)
                .orElse(ResponseEntity.noContent().build());
    }

    // 배틀 포기
    @DeleteMapping("/{battleId}/abandon")
    public ResponseEntity<Void> abandonBattle(
            @PathVariable Long battleId,
            @AuthenticationPrincipal CustomUserDetails u) {
        adventureService.abandonBattle(u.getUserId(), battleId);
        return ResponseEntity.ok().build();
    }

    // 모험 시작
    @PostMapping("/start")
    public ResponseEntity<BattleResponse> startBattle(
            @RequestParam Long stageId,
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(
                adventureService.startBattle(u.getUserId(), stageId));
    }

    // 룰렛 카드 고르기 (turn = 룰렛이 나온 턴, card = 0~2)
    @PostMapping("/{battleId}/pick")
    public ResponseEntity<BattleResponse> pickCard(
            @PathVariable Long battleId,
            @RequestParam int turn,
            @RequestParam int card,
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(
                adventureService.pickCard(u.getUserId(), battleId, turn, card));
    }

    // 보상 확인
    @PostMapping("/{battleId}/confirm")
    public ResponseEntity<AdventureConfirmResponse> confirmRewards(
            @PathVariable Long battleId,
            @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(
                adventureService.confirmRewards(u.getUserId(), battleId));
    }
}