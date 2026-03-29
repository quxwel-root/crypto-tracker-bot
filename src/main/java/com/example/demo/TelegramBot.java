package com.example.demo;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.util.*;


@Component
public class TelegramBot extends TelegramLongPollingBot {

    @Value("${bot.name}")
    private String botName;

    @Value("${bot.token}")
    private String botToken;

    @Override
    public String getBotUsername() {
        return botName;
    }

    @Override
    public String getBotToken() {
        return botToken;
    }

    @Autowired
    private UserRepository userRepository;
    private Set<Long> activeUsers = new HashSet<>();
    private Map<String, Double> lastPrices = new HashMap<>();
    private Map<Long, UserState> userStates = new HashMap<>();
    private Map<Long, String> tempCoinSelection = new HashMap<>();

    @Autowired private AlertRepository alertRepository;


    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            String messageText = update.getMessage().getText();
            long chatId = update.getMessage().getChatId();

            UserState currentState = userStates.getOrDefault(chatId, UserState.FREE);

            if (currentState == UserState.WAITING_FOR_COIN) {
                String coin = messageText.toUpperCase().trim();
                double initialPrice = currencyService.getRawPrice(coin);

                if (initialPrice <= 0) {
                    sendMessage(chatId, "Я не знайшов таку монету '" +coin + "' на біржі. Перевірь назву (наприклад, BTC або ETH) і спробуй ще раз:");
                    return;
                }

                tempCoinSelection.put(chatId, coin);
                sendMessage(chatId, "Знайшов " +coin + " (Ціна: \" +initialPrice+ \"$). Тепер напиши поріг відстеження:");
                userStates.put(chatId, UserState.WAITING_FOR_THRESHOLD);
                return;
            }

            else if (currentState == UserState.WAITING_FOR_THRESHOLD) {
                try {
                    double threshold = Double.parseDouble(messageText.trim());

                    if (threshold <= 0) {
                        sendMessage(chatId, "Поріг ціни має бути більше нуля (наприклад, 10.5). Спробуй ще раз:");
                        return;
                    }

                    String coin = tempCoinSelection.get(chatId);
                    AlertEntity newAlert = new AlertEntity(chatId, coin, threshold);

                    try {
                        alertRepository.save(newAlert);
                        sendMessage(chatId, " Налаштовано! Я повідомлю, коли " + coin + " змінить ціну на " + threshold + "$");

                        userStates.put(chatId, UserState.FREE);
                        tempCoinSelection.remove(chatId);

                    } catch (Exception e) {
                        System.err.println("Помилка бази: " + e.getMessage());
                        sendMessage(chatId, "Сталася помилка на сервері. Ваша підписка не була збережена. Спробуйте пізніше.");
                        userStates.put(chatId, UserState.FREE);
                    }

                } catch (NumberFormatException e) {

                    sendMessage(chatId, "Напишіть цифру (наприклад: 50):");
                }
                return;
            }

            else if (currentState == UserState.WAITING_FOR_DELETE_SELECTION) {
                try {
                    int index = Integer.parseInt(messageText.trim()) - 1;
                    List<AlertEntity> userAlerts = alertRepository.findByChatId(chatId);

                    if (index >= 0 && index < userAlerts.size()) {
                        AlertEntity alertToDelete = userAlerts.get(index);

                        alertRepository.delete(alertToDelete);

                        sendMessage(chatId, "Підписку на " + alertToDelete.getCoin() + "видалено");
                    } else {
                        sendMessage(chatId, "Невірний номер. Спробуйте ще раз або напишіть /start для скасування. ");
                        return;
                    }

                } catch (NumberFormatException e) {
                    sendMessage(chatId, "Введіть тільки число (номер зі списку)");
                    return;
                }
                userStates.put(chatId,UserState.FREE);
                return;
            }


            if (messageText.equals("/start")) {
                UserEntity user = new UserEntity(chatId, update.getMessage().getChat().getFirstName());
                userRepository.save(user);
                sendMessage(chatId, "Привіт! обери валюту на кнопках нижче: ");
            }

            if (messageText.equals("/my_alerts") || messageText.equals("Мої подписки")) {
                List<AlertEntity> userAlerts = alertRepository.findByChatId(chatId);

                if (userAlerts.isEmpty()) {
                    sendMessage(chatId, "У вас поки немає активних підписок. Натисніть /set_alert щоб додати. ");
                }
                else {
                    StringBuilder response = new StringBuilder("**Ваші активні підписки:**\n\n");
                    int counter = 1;

                    for (AlertEntity alert : userAlerts) {
                        response.append(counter).append(". ")
                                .append(alert.getCoin())
                                .append(" (поріг: ").append(alert.getThreshold()).append(" $)\n");
                        counter++;
                    }
                    sendMessage(chatId, response.toString());
                }
            }

            if (messageText.equals("/set_alert")) {
                userStates.put(chatId, UserState.WAITING_FOR_COIN);
                sendMessage(chatId, "Яку монету відстежувати? (наприклад, ETH)");
                return;
            }

            if (messageText.equals("/delete")) {
                List<AlertEntity> userAlerts = alertRepository.findByChatId(chatId);

                if (userAlerts.isEmpty()) {
                    sendMessage(chatId, "У вас немає активних підписок для видалення.");
                } else {
                    StringBuilder response = new StringBuilder("Який алерт видалити? Напишіть тільки цифру:\n\n");
                    for (int i = 0; i < userAlerts.size(); i++) {
                        response.append(i+1).append(". ")
                                .append(userAlerts.get(i).getCoin()).append("\n");
                    }
                    sendMessage(chatId, response.toString());
                    userStates.put(chatId, UserState.WAITING_FOR_DELETE_SELECTION);
                }
            }

            if (messageText.startsWith("/add ")) {
                String newCoin = messageText.substring(5).toUpperCase().trim();

                userRepository.findById(chatId).ifPresent(user -> {
                    String currentCoins = user.getSubscribedCoins();

                    if (!currentCoins.contains(newCoin)) {
                        user.setSubscribedCoins(currentCoins + "," + newCoin);
                        userRepository.save(user);
                        sendMessage(chatId, " Монету " + newCoin + " додано! Тепер я стежу за нею.");
                    } else {
                        sendMessage(chatId, " Ви вже підписані на "+ newCoin);
                    }
                });
            }

            else if (messageText.equals("BTC") || messageText.equals("/BTC")) {
                sendMessage(chatId, "Ціна Bitcoin: " + currencyService.getPrice("BTC"));
            }
            else if (messageText.equals("ETH") || messageText.equals("/GET_ETH")) {
                sendMessage(chatId, "Ціна Ethereum: " + currencyService.getPrice("ETH"));
            }
            else {
                String price = currencyService.getPrice(messageText);
                sendMessage(chatId, "Результат для " + messageText + ": " + price);
            }
        }
    }

    @Scheduled(fixedRate = 60000)
    public void sendPriceAlerts() {
      Iterable<AlertEntity> allAlerts = alertRepository.findAll();

      for (AlertEntity alert : allAlerts) {
          String coin = alert.getCoin();
          double userThreshold = alert.getThreshold();
          long chatId = alert.getChatId();

          double currentPrice = currencyService.getRawPrice(coin);
          if (currentPrice == 0.0) continue;

          double lastPrice = lastPrices.getOrDefault(coin, 0.0);

          if (lastPrice == 0.0) {
              lastPrices.put(coin, currentPrice);
              continue;
          }

          double difference = Math.abs(currentPrice = lastPrice);

          if (difference >= userThreshold) {
              String alertText = " Сигнал по " + coin + "!\n" + "Ціна змінилася на: " + String.format("%.2f",difference) + " $\n" +
                      "Поточна ціна: " + currentPrice + " $\n" + "Ваш поріг: " +userThreshold+ " $";

              sendMessage(chatId, alertText);

              lastPrices.put(coin, currentPrice);
          }
        }
      }


    @Autowired
    private CurrencyService currencyService;


    private void sendMessage(long chatId, String textToSend) {
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText(textToSend);


        ReplyKeyboardMarkup keyboardMarkup = new ReplyKeyboardMarkup();
        List<KeyboardRow> keyboardRows = new ArrayList<>();

        KeyboardRow row = new KeyboardRow();
        row.add("BTC");
        row.add("ETH");

        keyboardRows.add(row);
        keyboardMarkup.setKeyboard(keyboardRows);
        keyboardMarkup.setResizeKeyboard(true);

        message.setReplyMarkup(keyboardMarkup);


        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}
