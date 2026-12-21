package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.CharacterStatResponse;
import com.holyhabit.holyhabit.controller.dto.EvolutionResponse;
import com.holyhabit.holyhabit.entity.*;
import com.holyhabit.holyhabit.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

// 전직: 캐릭터 + 조각 → 새 캐릭터 (레벨·스탯은 그대로, 무조건 성공)
// 전직 종류는 characters 표의 base_character_id 로 정함 → 행만 추가하면 종류가 늘어남
@Slf4j
@Service
@RequiredArgsConstructor
public class EvolutionService {

    public static final int MIN_LEVEL = 5;
    public static final int FIRST_COST = 8;      // 첫 전직 (조각은 1번 행성 퀘스트로 받음)
    public static final int NEXT_COST = 30;      // 그다음 전직부터
    public static final int EXCHANGE_COST = 10;  // 흔한 재료 10개 = 조각 1개
    private static final Random random = new Random();

    private final CharacterRepository characterRepository;
    private final CharacterStatRepository characterStatRepository;
    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final ItemService itemService;

    static int cost(User user) {
        return user.getFirstEvolvedAt() == null ? FIRST_COST : NEXT_COST;
    }

    // 전직 창에 보여 줄 것
    @Transactional(readOnly = true)
    public EvolutionResponse getEvolutions(Long userId, Long statId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));
        CharacterStat stat = myCharacter(userId, statId);
        List<EvolutionResponse.Option> options = characterRepository
                .findAllByBaseCharacterIdOrderByIdAsc(stat.getCharacter().getId()).stream()
                .map(c -> {
                    Item piece = pieceOf(c);
                    return new EvolutionResponse.Option(c.getId(), c.getName(), c.getDescription(), c.getImageKey(),
                            c.getSkillDamage(), c.getMaxLevel(),
                            piece.getId(), piece.getName(), itemService.quantityOf(userId, piece));
                }).toList();
        int common = itemRepository.findByItemKey(Item.KEY_COMMON_MATERIAL)
                .map(i -> itemService.quantityOf(userId, i)).orElse(0);
        return new EvolutionResponse(MIN_LEVEL, cost(user), user.getFirstEvolvedAt() != null,
                common, EXCHANGE_COST, options);
    }

    @Transactional
    public CharacterStatResponse evolve(Long userId, Long statId, Long characterId) {
        // 연달아 눌러도 한 번만 (유저 행 잠금이 첫 조회)
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));
        CharacterStat stat = myCharacter(userId, statId);
        GameCharacter next = characterRepository.findById(characterId)
                .filter(c -> stat.getCharacter().getId().equals(c.getBaseCharacterId()))
                .orElseThrow(() -> new RuntimeException("이 캐릭터가 할 수 없는 전직이에요."));
        if (stat.getLevel() < MIN_LEVEL) {
            throw new RuntimeException(MIN_LEVEL + "레벨부터 전직할 수 있어요.");
        }
        int cost = cost(user);
        itemService.spendMaterial(userId, pieceOf(next), cost); // 모자라면 여기서 멈춤
        stat.evolveTo(next);
        user.markEvolved();
        log.info("userId={} 전직 statId={} → characterId={} (조각 {}개)", userId, statId, characterId, cost);
        return new CharacterStatResponse(stat);
    }

    // 흔한 재료 → 조각 (첫 전직 뒤부터)
    @Transactional
    public void exchange(Long userId, Long pieceId, int count) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));
        if (user.getFirstEvolvedAt() == null) {
            throw new RuntimeException("첫 전직을 하면 바꿀 수 있어요.");
        }
        if (count < 1 || count > 1000) {
            throw new RuntimeException("개수를 다시 확인해 주세요.");
        }
        Item piece = itemRepository.findById(pieceId)
                .filter(i -> Item.TYPE_MATERIAL.equals(i.getType()) && Boolean.TRUE.equals(i.getIsActive())
                        && !Item.KEY_COMMON_MATERIAL.equals(i.getItemKey()))
                .orElseThrow(() -> new RuntimeException("바꿀 수 없는 재료예요."));
        Item common = itemRepository.findByItemKey(Item.KEY_COMMON_MATERIAL)
                .orElseThrow(() -> new RuntimeException("흔한 재료가 없습니다."));
        itemService.spendMaterial(userId, common, EXCHANGE_COST * count);
        itemService.addMaterial(userId, piece.getItemKey(), count, "EXCHANGE");
    }

    // 이겼을 때 조각 1개. 나온 조각 이름, 안 나왔으면 null
    @Transactional
    public String tryDropPiece(Long userId, Stage stage) {
        String key = rollPiece(stage.getPieceChance(), stage.getPieceKeys(), random);
        if (key == null || itemService.addMaterial(userId, key, 1, "BATTLE") == 0) return null;
        return itemRepository.findByItemKey(key).map(Item::getName).orElse(null);
    }

    static String rollPiece(Double chance, String keys, Random rnd) {
        if (chance == null || keys == null || rnd.nextDouble() >= chance) return null;
        List<String> list = Arrays.stream(keys.split(",")).map(String::trim).filter(k -> !k.isEmpty()).toList();
        return list.isEmpty() ? null : list.get(rnd.nextInt(list.size()));
    }

    private Item pieceOf(GameCharacter evolved) {
        return itemRepository.findByItemKey(evolved.getPieceKey() == null ? "" : evolved.getPieceKey())
                .orElseThrow(() -> new RuntimeException("전직에 쓸 조각이 아직 없어요."));
    }

    private CharacterStat myCharacter(Long userId, Long statId) {
        return characterStatRepository.findById(statId)
                .filter(s -> s.getUser().getId().equals(userId))
                .orElseThrow(() -> new RuntimeException("캐릭터를 찾을 수 없습니다."));
    }
}
