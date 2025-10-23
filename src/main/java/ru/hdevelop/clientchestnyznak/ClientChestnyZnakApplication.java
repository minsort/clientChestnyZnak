package ru.hdevelop.clientchestnyznak;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.concurrent.TimeUnit;

@SpringBootApplication
public class ClientChestnyZnakApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClientChestnyZnakApplication.class, args);
        CrptApi.IntroGoodsProducedRF producedRussian = new CrptApi.IntroGoodsProducedRF(TimeUnit.SECONDS, 3);
        producedRussian.createDocPutCirculationRF(new Object(),"","","");
    }

}
