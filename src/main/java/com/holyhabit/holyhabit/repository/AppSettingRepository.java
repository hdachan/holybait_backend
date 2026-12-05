package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.AppSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppSettingRepository extends JpaRepository<AppSetting, String> {
}
