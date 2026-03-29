package com.example.demo;


import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    private Long chatId;

    private String userName;

    public UserEntity() {}

    public UserEntity(Long chatId, String userName) {
        this.chatId = chatId;
        this.userName = userName;
    }

    public Long getChatId() {return chatId; }
    public void setChatId(Long chatId) { this.chatId = chatId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    private String subscribedCoins = "BTC, ETH, SOL";

    public String getSubscribedCoins() { return subscribedCoins; }
    public void setSubscribedCoins(String subscribedCoins) { this.subscribedCoins = subscribedCoins; }

}