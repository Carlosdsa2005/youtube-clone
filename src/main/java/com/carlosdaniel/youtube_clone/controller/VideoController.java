package com.carlosdaniel.youtube_clone.controller;

import com.carlosdaniel.youtube_clone.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/videos")
public class VideoController {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    // A rota que receberá o arquivo gigante de vídeo
    @PostMapping("/upload")
    public ResponseEntity<String> uploadVideo(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("O arquivo de vídeo não pode ser vazio!");
        }

        try {
            // 1. Gera um ID único para o vídeo e define onde salvar temporariamente
            String videoId = UUID.randomUUID().toString();
            String caminhoLocal = System.getProperty("java.io.tmpdir") + videoId + "_" + file.getOriginalFilename();

            // Salva o arquivo fisicamente na pasta temporária do sistema operacional
            file.transferTo(new File(caminhoLocal));

            // 2. A Mágica Assíncrona: Cria a mensagem e envia para a fila do RabbitMQ
            // A mensagem carrega apenas o ID e o caminho de onde o arquivo está guardado
            String mensagemDaFila = videoId + ";" + caminhoLocal;
            rabbitTemplate.convertAndSend(RabbitMQConfig.FILA_VIDEOS, mensagemDaFila);

            System.out.println("📤 Vídeo recebido e mensagem enviada para a fila: " + caminhoLocal);

            // 3. Responde ao usuário com Status HTTP 202 (Accepted)
            // Isso avisa que a requisição foi aceita para processamento, mas o processamento não foi concluído.
            return ResponseEntity.accepted().body("Upload concluído! Seu vídeo está na fila de processamento. ID: " + videoId);

        } catch (IOException e) {
            return ResponseEntity.internalServerError().body("Falha catastrófica ao tentar salvar o arquivo.");
        }
    }
}