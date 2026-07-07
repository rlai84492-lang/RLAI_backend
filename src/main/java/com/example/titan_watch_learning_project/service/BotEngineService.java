package com.example.titan_watch_learning_project.service;//package com.example.titan_watch_learning_project.service;

public interface BotEngineService {
    void processIncomingMessage(String phone, String messageText, String buttonPayload, Long customerId, String customerName);
}