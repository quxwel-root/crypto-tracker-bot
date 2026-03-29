package com.example.demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.URI;


@Service
public class CurrencyService {

    @Autowired
    private RestTemplate restTemplate;

  public String getPrice(String symbol) {

      String pair = symbol.toUpperCase().trim() + "USDT";

      String url = String.format("https://api.binance.com/api/v3/ticker/price?symbol=%s", pair);

      try {
          String response = restTemplate.getForObject(url, String.class);

          if (response == null) return "Сервіс Binance не відповів";

          ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(response);

            String price = root.get("price").asText();
            return String.format("%.2f USD", Double.parseDouble(price));

      } catch (Exception e) {
          System.out.println("LOG ERROR: " + e.getMessage());
          return "Помилка (можливо такої монети" +symbol+ "немає на Binance)";
      }
  }

public double getRawPrice(String symbol) {
      String pair = symbol.toUpperCase().trim() + "USDT";
      String url = String.format("https://api.binance.com/api/v3/ticker/price?symbol=%s", pair);

      try {
String response = restTemplate.getForObject(url, String.class);
if (response == null) return 0.0;

ObjectMapper mapper = new ObjectMapper();
JsonNode root = mapper.readTree(response);

return root.get("price").asDouble();
      } catch (Exception e) {
          return 0.0;
      }
  }

}
