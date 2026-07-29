package com.carlosdaniel.youtube_clone.service;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;

@Service
public class VideoWorker {

    @RabbitListener(queues = "video.upload.queue")
    public void processarVideo(String mensagemDaFila) {
        try {
            System.out.println("\n👷 Worker acordou! Recebeu a tarefa: " + mensagemDaFila);

            // Quebra a mensagem garantindo que temos as duas partes (ID e Caminho)
            String[] partes = mensagemDaFila.split(";");

            // Correção aplicada: O Java começa a contar do 0!
            String videoId = partes[0]; // Índice 0 para o ID
            String caminhoArquivoBruto = partes[1]; // Índice 1 para o Caminho

            // Extrai apenas a pasta e o nome do arquivo para passar como volume para o Docker
            File arquivoBruto = new File(caminhoArquivoBruto);
            String diretorio = arquivoBruto.getParent();
            String nomeArquivoBruto = arquivoBruto.getName();

            // Define o nome do novo arquivo que será gerado (ex: video_720p.mp4)
            String nomeArquivoProcessado = nomeArquivoBruto.replace(".", "_720p.");

            System.out.println("⏳ Iniciando a conversão limpa com FFmpeg (via Docker) para o vídeo: " + videoId);

            // O ProcessBuilder invoca o Docker de forma isolada na sua máquina
            ProcessBuilder processBuilder = new ProcessBuilder(
                    "docker", "run", "--rm",
                    "-v", diretorio + ":/workspace", // Mapeia a pasta temporária do Windows para dentro do Docker
                    "jrottenberg/ffmpeg:4.1-scratch", // Imagem oficial enxuta do FFmpeg
                    "-y",
                    "-i", "/workspace/" + nomeArquivoBruto, // Arquivo de entrada (bruto)
                    "-vf", "scale=-2:720", // Redimensiona para a resolução 720p HD
                    "-c:v", "libx264", // Codec de vídeo para web
                    "-preset", "fast",
                    "-crf", "28", // Compressão amigável para a internet
                    "/workspace/" + nomeArquivoProcessado // Arquivo de saída (convertido)
            );

            // Redireciona os erros e logs do Docker para que possamos ler no console do Java
            processBuilder.redirectErrorStream(true);
            Process processo = processBuilder.start();

            // Lê o log do terminal para o Java não travar esperando
            BufferedReader reader = new BufferedReader(new InputStreamReader(processo.getInputStream()));
            String linha;
            while ((linha = reader.readLine()) != null) {
                // Descomente a linha abaixo se quiser ver os logs detalhados (matriz de conversão) do FFmpeg
                // System.out.println("[DOCKER FFMPEG]: " + linha);
            }

            // O Java fica esperando pacientemente o contêiner do Docker finalizar e se destruir
            int exitCode = processo.waitFor();

            if (exitCode == 0) {
                System.out.println("✅ Sucesso! Vídeo convertido (720p).");
                System.out.println("☁ Iniciando Etapa 2: Upload para o MinIO (S3)...");

                // 1. Configura o cliente S3 para apontar para o seu MinIO local na porta 9000
                software.amazon.awssdk.services.s3.S3Client s3 = software.amazon.awssdk.services.s3.S3Client.builder()
                        .endpointOverride(java.net.URI.create("http://localhost:9000"))
                        .credentialsProvider(software.amazon.awssdk.auth.credentials.StaticCredentialsProvider.create(
                                software.amazon.awssdk.auth.credentials.AwsBasicCredentials.create("admin", "12345678")))
                        .region(software.amazon.awssdk.regions.Region.US_EAST_1) // Região fake padrão
                        .build();

                // 2. Prepara a requisição de upload apontando para o bucket que criamos
                software.amazon.awssdk.services.s3.model.PutObjectRequest putOb = software.amazon.awssdk.services.s3.model.PutObjectRequest.builder()
                        .bucket("youtube-videos")
                        .key(nomeArquivoProcessado)
                        .build();

                // 3. Pega o arquivo físico na sua pasta local e faz o upload!
                java.io.File arquivoParaUpload = new java.io.File(diretorio + java.io.File.separator + nomeArquivoProcessado);
                s3.putObject(putOb, software.amazon.awssdk.core.sync.RequestBody.fromFile(arquivoParaUpload));

                System.out.println("🎉 GOL! Upload concluído com sucesso!");
                System.out.println("🌐 URL Pública: http://localhost:9000/youtube-videos/" + nomeArquivoProcessado);

                // Opcional: Apagar os arquivos locais aqui para não lotar seu HD
                // arquivoBruto.delete();
                // arquivoParaUpload.delete();

            } else {
                System.err.println("❌ Ocorreu um erro no contêiner do FFmpeg. Código de saída: " + exitCode);
            }

        } catch (Exception e) {
            // Nossa barreira de proteção (Evita o loop infinito da Poison Pill)
            System.err.println("❌ Erro fatal ao processar o vídeo. Mensagem descartada.");
            e.printStackTrace();
        }
    }
}