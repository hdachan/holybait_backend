package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.UserItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface UserItemRepository extends JpaRepository<UserItem, Long> {

    @Query("SELECT ui FROM UserItem ui JOIN FETCH ui.item i " +
            "WHERE ui.user.id = :userId AND i.type = :type")
    List<UserItem> findAllByUserIdAndType(@Param("userId") Long userId, @Param("type") String type);

    Optional<UserItem> findByUserIdAndItemId(Long userId, Long itemId);

    // 개수를 바꿀 때 (행 잠금)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ui FROM UserItem ui WHERE ui.user.id = :userId AND ui.item.id = :itemId")
    Optional<UserItem> findForUpdate(@Param("userId") Long userId, @Param("itemId") Long itemId);
}
