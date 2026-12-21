package org.sid.creditservice.repositories;

import org.sid.creditservice.entities.TelegramLinkCode;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TelegramLinkCodeRepository extends JpaRepository<TelegramLinkCode, String> {
    void deleteByOwnerUserId(String userId);
}
