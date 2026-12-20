package com.locaflix.server.repository;

import com.locaflix.server.domain.ServerSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ServerSettingRepository extends JpaRepository<ServerSetting, String> {
}
