
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class ConfigLoader {
    private Properties prop = new Properties();

    public ConfigLoader(String fileName) {
        try (InputStream input = new FileInputStream(fileName)) {
            // Carrega o arquivo de propriedades
            prop.load(input);
        } catch (IOException ex) {
            System.err.println("ERRO CRÍTICO: Não foi possível encontrar o arquivo de configuração '" + fileName + "'");
            System.err.println("Certifique-se de que o arquivo está na mesma pasta que o arquivo .jar");
            // Encerra a aplicação se o arquivo de configuração não for encontrado.
            System.exit(1); 
        }
    }

    public String getProperty(String key) {
        String value = prop.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            System.err.println("ERRO CRÍTICO: A propriedade '" + key + "' não foi encontrada ou está vazia no arquivo de configuração.");
            System.exit(1);
        }
        return value;
    }
}