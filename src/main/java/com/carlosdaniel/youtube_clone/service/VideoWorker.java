package com.carlosdaniel.youtube_clone.service;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class VideoWorker {

    @RabbitListener(queues = "video.upload.queue")
    public void processarVideo(String mensagemDaFila) {
        try {
            System.out.println("👷 Worker acordou! Recebeu a tarefa: " + mensagemDaFila);

            // Quebra a mensagem garantindo que temos as duas partes
            String[] partes = mensagemDaFila.split(";");
            String videoId = partes[0]; // Pega a primeira parte (ID)
            String caminhoArquivo = partes[1]; // Pega a segunda parte (Caminho)

            System.out.println("⏳ Iniciando processamento pesado (Simulando FFmpeg) para o vídeo: " + videoId);

            // Simula os 10 segundos de processamento do vídeo
            Thread.sleep(10000);

            System.out.println("✅ Processamento concluído! Vídeo " + videoId + " pronto para Nuvem (AWS S3).");

        } catch (Exception e) {
            // Agora capturamos QUALQUER ERRO (Exception genérica)!
            // Se a mensagem for "venenosa", ela cai aqui e não volta pra fila.
            System.err.println("❌ Erro fatal ao processar o vídeo. Mensagem descartada: " + mensagemDaFila);
            System.err.println("Motivo: " + e.getMessage());
        }
    }
}
