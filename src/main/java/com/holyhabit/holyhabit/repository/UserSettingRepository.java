package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.UserSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserSettingRepository extends JpaRepository<UserSetting, Long> {
}
