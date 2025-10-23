package ru.hdevelop.clientchestnyznak;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.concurrent.TimeUnit;

@SpringBootApplication
public class ClientChestnyZnakApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClientChestnyZnakApplication.class, args);
        CrptApi.IntroGoodsProducedRussian producedRussian = new CrptApi.IntroGoodsProducedRussian("http://", TimeUnit.SECONDS, 3);
        producedRussian.createDocPutCirculationRF(new Object(), "jj");
    }

}
