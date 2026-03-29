package com.example.demo;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface AlertRepository extends CrudRepository<AlertEntity, Long> {
    List<AlertEntity> findByChatId(Long chatId);
}
