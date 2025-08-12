import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.TimeUnit;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import kong.unirest.Unirest;
public class SiteMonitorBot {

    // --- CONFIGURAÇÕES ---
	private static int TTEMPO_HAST = 5;
	private static String SITE_URL;
    private static String TELEGRAM_TOKEM;
    private static String TELEGRAM_CHAT_ID;
    private static String SELETOR_CONTEUDO_ESTAVEL;
    private static boolean ENVIAR_ALERTA_SEM_MODIFICACAO = true; // Pode manter esta aqui ou mover para o config

    private static String hashAnterior = "";

    public static void main(String[] args) throws InterruptedException {
        // ========== CARREGANDO A CONFIGURAÇÃO ==========
        System.out.println("Carregando configurações do arquivo config.properties...");
        ConfigLoader config = new ConfigLoader("config.properties");
        
        SITE_URL = config.getProperty("SITE_URL");
        TELEGRAM_TOKEM = config.getProperty("TELEGRAM_TOKEM");
        TELEGRAM_CHAT_ID = config.getProperty("TELEGRAM_CHAT_ID");
        SELETOR_CONTEUDO_ESTAVEL = config.getProperty("SELETOR_CONTEUDO_ESTAVEL");
        // ===============================================
        System.out.println("Iniciando monitoramento do site...");
        enviarAlertaTelegram("🤖 O monitoramento do site " + SITE_URL + " foi iniciado.");

        while (true) {
            verificarSite();
            System.out.println("Aguardando " + TTEMPO_HAST + " minutos para a próxima verificação...");
            TimeUnit.MINUTES.sleep(TTEMPO_HAST);
        }
    }

    public static void verificarSite() {
        try {
            // Unirest busca o HTML completo do site como um texto (String).
            String htmlContent = Unirest.get(SITE_URL).asString().getBody();

            // A biblioteca JSoup interpreta o texto HTML e o transforma em um objeto 'Document'.
            Document doc = Jsoup.parse(htmlContent);

            // Usando o seletor CSS, selecionamos APENAS o elemento que nos interessa.
            Element conteudoEstavel = doc.selectFirst(SELETOR_CONTEUDO_ESTAVEL);
            
            // É crucial verificar se o seletor foi encontrado na página.
            if (conteudoEstavel == null) {
                System.err.println("ERRO CRÍTICO: O seletor CSS '" + SELETOR_CONTEUDO_ESTAVEL + "' não foi encontrado na página.");
                enviarAlertaTelegram("🚨 ALERTA: Não foi possível encontrar a área de conteúdo para monitorar no site " + SITE_URL + ". Verifique o seletor CSS nas configurações!");
                return; // Para a execução deste ciclo para evitar mais erros.
            }

            // Extraí o HTML apenas desse elemento específico para verificação.
            String conteudoParaVerificar = conteudoEstavel.html();

            // Calcula o hash apenas do conteúdo filtrado.
            String hashAtual = calcularHash(conteudoParaVerificar.getBytes(StandardCharsets.UTF_8));

            if (hashAnterior.isEmpty()) {
                hashAnterior = hashAtual;
                System.out.println("Hash inicial do conteúdo selecionado ('" + SELETOR_CONTEUDO_ESTAVEL + "') foi armazenado.");
            } else if (!hashAtual.equals(hashAnterior)) {
                System.out.println("MODIFICAÇÃO DETECTADA!");
                System.out.println("Hash Anterior: " + hashAnterior);
                System.out.println("Hash Atual:    " + hashAtual);
                
                enviarAlertaTelegram("⚠️ Alerta: O conteúdo da seção '" + SELETOR_CONTEUDO_ESTAVEL + "' do site " + SITE_URL + " foi MODIFICADO!");
                hashAnterior = hashAtual; // Atualiza o hash para a nova versão "oficial".
            } else {
                System.out.println("Nenhuma modificação encontrada no conteúdo selecionado.");
                if (ENVIAR_ALERTA_SEM_MODIFICACAO) {
                    enviarAlertaTelegram("✅ O site " + SITE_URL + " continua estável. Nenhuma modificação detectada na seção '" + SELETOR_CONTEUDO_ESTAVEL + "'.");
                }
            }
        } catch (Exception e) {
            String mensagemErro = "🚨 ALERTA: Não foi possível conectar ou processar o site " + SITE_URL + ". Verifique se o site está online e se o seletor está correto. (Erro: " + e.getMessage() + ")";
            enviarAlertaTelegram(mensagemErro);
            System.err.println("Ocorreu uma exceção durante a verificação:");
            e.printStackTrace(); // Imprime o erro detalhado no console para ajudar a depurar.
        }
    }

    private static String calcularHash(byte[] content) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hashBytes = digest.digest(content);
        
        StringBuilder hexString = new StringBuilder();
        for (byte b : hashBytes) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }

    public static void enviarAlertaTelegram(String mensagem) {
        try {
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
            SimpleTelegramSender bot = new SimpleTelegramSender(TELEGRAM_TOKEM);
            
            SendMessage sendMessage = new SendMessage();
            sendMessage.setChatId(TELEGRAM_CHAT_ID);
            sendMessage.setText(mensagem);
            
            bot.execute(sendMessage);
            System.out.println("Alerta enviado para o Telegram.");
        } catch (TelegramApiException e) {
            System.err.println("Erro CRÍTICO ao enviar alerta para o Telegram: " + e.getMessage());
        }
    }

    static class SimpleTelegramSender extends TelegramLongPollingBot {
        public SimpleTelegramSender(String botToken) {
            super(botToken);
        }
        @Override public void onUpdateReceived(Update update) {}
        @Override public String getBotUsername() { return "SiteMonitorBot"; }
    }
}
