package com.example.demo;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class AlertEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long chatId;
    private String coin;
    private double threshold;

    private AlertEntity() {}

    public AlertEntity (Long chatId, String coin, double threshold) {
        this.chatId = chatId;
        this.coin = coin;
        this.threshold = threshold;
    }

    public Long getChatId() {
        return chatId;
    }


    public void setChatId(Long chatId) {
        this.chatId = chatId;
    }


    public String getCoin() {
        return coin;
    }


    public void setCoin(String coin) {
        this.coin = coin;
    }


    public double getThreshold() {
        return threshold;
    }


    public void setThreshold(double threshold) {
        this.threshold = threshold;
    }


    public Long getId() {
        return id;
    }
}
