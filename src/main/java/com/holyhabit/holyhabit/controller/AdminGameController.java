package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.controller.dto.AdminDtos.*;
import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.service.AdminGameService;
import com.holyhabit.holyhabit.service.BattleSkillService;
import com.holyhabit.holyhabit.service.GameRuleService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 관리자 사이트: 게임 데이터 (2026-12-05)
 * 아이템·몬스터·퀘스트·구역·행성. 지우기 없음 (숨기기·연결 끊기만)
 */
@RestController
@RequestMapping("/admin/game")
@RequiredArgsConstructor
public class AdminGameController {

    private final AdminGameService game;
    private final GameRuleService gameRules;
    private final BattleSkillService skills;

    @GetMapping("/options")
    public ResponseEntity<GameOptions> options() {
        return ResponseEntity.ok(game.options());
    }

    // ── 캐릭터·전직 ──
    @GetMapping("/characters")
    public ResponseEntity<List<CharacterInfoDto>> characters() {
        return ResponseEntity.ok(game.characters());
    }

    @PostMapping("/characters")
    public ResponseEntity<List<CharacterInfoDto>> createCharacter(@AuthenticationPrincipal CustomUserDetails a,
                                                                  @RequestBody CharacterRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.createCharacter(a.getUserId(), body, req.getRemoteAddr()));
    }

    @PutMapping("/characters/{id}")
    public ResponseEntity<List<CharacterInfoDto>> updateCharacter(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                                  @RequestBody CharacterRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.updateCharacter(a.getUserId(), id, body, req.getRemoteAddr()));
    }

    // ── 게임 규칙 (카드 비율·전직 비용·경험치 표 등) ──
    @GetMapping("/rules")
    public ResponseEntity<GameRules> rules() {
        return ResponseEntity.ok(gameRules.rules());
    }

    @PutMapping("/rules")
    public ResponseEntity<GameRules> updateRules(@AuthenticationPrincipal CustomUserDetails a,
                                                 @RequestBody GameRulesRequest body, HttpServletRequest req) {
        gameRules.update(a.getUserId(), body, req.getRemoteAddr());
        gameRules.reload(); // 저장이 끝난 뒤에 반영
        return ResponseEntity.ok(gameRules.rules());
    }

    // ── 아이템 ──
    @GetMapping("/items")
    public ResponseEntity<List<ItemDto>> items() {
        return ResponseEntity.ok(game.items());
    }

    @PostMapping("/items")
    public ResponseEntity<ItemDto> createItem(@AuthenticationPrincipal CustomUserDetails a,
                                              @RequestBody ItemRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.createItem(a.getUserId(), body, req.getRemoteAddr()));
    }

    @PutMapping("/items/{id}")
    public ResponseEntity<ItemDto> updateItem(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                              @RequestBody ItemRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.updateItem(a.getUserId(), id, body, req.getRemoteAddr()));
    }

    // ── 몬스터 ──
    @GetMapping("/monsters")
    public ResponseEntity<List<MonsterDto>> monsters() {
        return ResponseEntity.ok(game.monsters());
    }

    @PostMapping("/monsters")
    public ResponseEntity<MonsterDto> createMonster(@AuthenticationPrincipal CustomUserDetails a,
                                                    @RequestBody MonsterRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.createMonster(a.getUserId(), body, req.getRemoteAddr()));
    }

    @PutMapping("/monsters/{id}")
    public ResponseEntity<MonsterDto> updateMonster(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                    @RequestBody MonsterRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.updateMonster(a.getUserId(), id, body, req.getRemoteAddr()));
    }

    // ── 몬스터 스킬 (모양·비율) ──
    @GetMapping("/skills")
    public ResponseEntity<List<SkillDto>> skills() {
        return ResponseEntity.ok(skills.list());
    }

    @PostMapping("/skills")
    public ResponseEntity<SkillDto> createSkill(@AuthenticationPrincipal CustomUserDetails a,
                                                @RequestBody SkillRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(skills.create(a.getUserId(), body, req.getRemoteAddr()));
    }

    @PutMapping("/skills/{id}")
    public ResponseEntity<SkillDto> updateSkill(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                @RequestBody SkillRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(skills.update(a.getUserId(), id, body, req.getRemoteAddr()));
    }

    // 몬스터 전용 스킬 (수정·숨기기는 PUT /skills/{id})
    @GetMapping("/monsters/{id}/skills")
    public ResponseEntity<List<SkillDto>> monsterSkills(@PathVariable Long id) {
        return ResponseEntity.ok(skills.listForMonster(id));
    }

    @PostMapping("/monsters/{id}/skills")
    public ResponseEntity<SkillDto> createMonsterSkill(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                       @RequestBody SkillRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.createMonsterSkill(a.getUserId(), id, body, req.getRemoteAddr()));
    }

    @PostMapping("/monsters/{id}/skills/copy-defaults")
    public ResponseEntity<List<SkillDto>> copySkills(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                     HttpServletRequest req) {
        return ResponseEntity.ok(game.copySkillsToMonster(a.getUserId(), id, req.getRemoteAddr()));
    }

    @PostMapping("/monsters/{id}/skills/import")
    public ResponseEntity<List<SkillDto>> importSkills(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                       @RequestBody SkillImportRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.importSkillsToMonster(a.getUserId(), id, body.skillIds(), req.getRemoteAddr()));
    }

    // 몬스터 화면에서 맵 크기 바꾸기 (그 몬스터의 스테이지 전체)
    @PutMapping("/monsters/{id}/map-size")
    public ResponseEntity<MonsterDto> changeMapSize(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                    @RequestBody MapSizeRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.changeMonsterMapSize(a.getUserId(), id, body.size(), req.getRemoteAddr()));
    }

    // 몬스터 전용 스킬 하나 빼기
    @DeleteMapping("/skills/{id}")
    public ResponseEntity<Void> deleteSkill(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                            HttpServletRequest req) {
        skills.deleteMonsterSkill(a.getUserId(), id, req.getRemoteAddr());
        return ResponseEntity.ok().build();
    }

    // 전용 스킬 모두 빼기 = 스킬 모음으로 되돌리기
    @DeleteMapping("/monsters/{id}/skills")
    public ResponseEntity<List<SkillDto>> resetMonsterSkills(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                             HttpServletRequest req) {
        skills.resetMonster(a.getUserId(), id, req.getRemoteAddr());
        return ResponseEntity.ok(skills.listForMonster(id));
    }

    // ── 퀘스트 ──
    @GetMapping("/quests")
    public ResponseEntity<List<QuestDto>> quests() {
        return ResponseEntity.ok(game.quests());
    }

    @PostMapping("/quests")
    public ResponseEntity<QuestDto> createQuest(@AuthenticationPrincipal CustomUserDetails a,
                                                @RequestBody QuestRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.createQuest(a.getUserId(), body, req.getRemoteAddr()));
    }

    @PutMapping("/quests/{id}")
    public ResponseEntity<QuestDto> updateQuest(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                @RequestBody QuestRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.updateQuest(a.getUserId(), id, body, req.getRemoteAddr()));
    }

    // ── 구역 ──
    @GetMapping("/stages")
    public ResponseEntity<List<StageDto>> stages() {
        return ResponseEntity.ok(game.stages());
    }

    @PostMapping("/stages")
    public ResponseEntity<StageDto> createStage(@AuthenticationPrincipal CustomUserDetails a,
                                                @RequestBody StageRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.createStage(a.getUserId(), body, req.getRemoteAddr()));
    }

    @PutMapping("/stages/{id}")
    public ResponseEntity<StageDto> updateStage(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                @RequestBody StageRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.updateStage(a.getUserId(), id, body, req.getRemoteAddr()));
    }

    // ── 행성 + 구역 연결 ──
    @GetMapping("/planets")
    public ResponseEntity<List<PlanetDto>> planets() {
        return ResponseEntity.ok(game.planets());
    }

    @PostMapping("/planets")
    public ResponseEntity<List<PlanetDto>> createPlanet(@AuthenticationPrincipal CustomUserDetails a,
                                                        @RequestBody PlanetRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.createPlanet(a.getUserId(), body, req.getRemoteAddr()));
    }

    @PutMapping("/planets/{id}")
    public ResponseEntity<List<PlanetDto>> updatePlanet(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                        @RequestBody PlanetRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.updatePlanet(a.getUserId(), id, body, req.getRemoteAddr()));
    }

    // POST /admin/game/planets/{id}/stages  {"stageId":3,"sortOrder":2}
    @PostMapping("/planets/{id}/stages")
    public ResponseEntity<List<PlanetDto>> linkStage(@AuthenticationPrincipal CustomUserDetails a, @PathVariable Long id,
                                                     @RequestBody PlanetStageRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.linkStage(a.getUserId(), id, body, req.getRemoteAddr()));
    }

    // PUT /admin/game/planet-stages/{linkId}  {"sortOrder":1}
    @PutMapping("/planet-stages/{linkId}")
    public ResponseEntity<List<PlanetDto>> changeLinkOrder(@AuthenticationPrincipal CustomUserDetails a,
                                                           @PathVariable Long linkId,
                                                           @RequestBody PlanetStageRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(game.changeLinkOrder(a.getUserId(), linkId, body, req.getRemoteAddr()));
    }

    @DeleteMapping("/planet-stages/{linkId}")
    public ResponseEntity<List<PlanetDto>> unlinkStage(@AuthenticationPrincipal CustomUserDetails a,
                                                       @PathVariable Long linkId, HttpServletRequest req) {
        return ResponseEntity.ok(game.unlinkStage(a.getUserId(), linkId, req.getRemoteAddr()));
    }
}
