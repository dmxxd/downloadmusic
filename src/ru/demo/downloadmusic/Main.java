package ru.demo.downloadmusic;

import java.io.*;
import java.net.URL;
import java.net.HttpURLConnection;
import java.nio.channels.Channels;
import java.nio.channels.ReadableByteChannel;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.awt.Desktop;

public class Main {

    private static final String IN_FILE_TXT = "src\\ru\\demo\\downloadmusic\\inFile.txt";
    private static final String OUT_FILE_TXT = "src\\ru\\demo\\downloadmusic\\outFile.txt";
    private static final String PATH_TO_MUSIC = "src\\ru\\demo\\downloadmusic\\music\\";

    public static void main(String[] args) {
        new File(PATH_TO_MUSIC).mkdirs();

        extractMusicLinks();
        downloadMusicFiles();
    }

    private static void extractMusicLinks() {
        try (BufferedReader inFile = new BufferedReader(new FileReader(IN_FILE_TXT));
             BufferedWriter outFile = new BufferedWriter(new FileWriter(OUT_FILE_TXT))) {

            String urlLine;
            while ((urlLine = inFile.readLine()) != null) {
                if (urlLine.trim().isEmpty()) continue;

                processWebPage(urlLine, outFile);
            }

        } catch (IOException ex) {
            System.out.println("Ошибка при обработке файлов: " + ex.getMessage());
        }
    }

    private static void processWebPage(String pageUrl, BufferedWriter outFile) {
        try {
            URL url = new URL(pageUrl);
            String htmlContent;

            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
                htmlContent = reader.lines().collect(Collectors.joining("\n"));
            }

            findAndSaveAudioLinks(htmlContent, pageUrl, outFile);

        } catch (IOException ex) {
            System.err.println("Ошибка загрузки страницы " + pageUrl + ": " + ex.getMessage());
        }
    }

    private static void findAndSaveAudioLinks(String html, String baseUrl, BufferedWriter outFile) throws IOException {
        Pattern audioPattern = Pattern.compile(
                "(?:href|src|data-url|data-src|data-file)\\s*=\\s*[\"']([^\"']*\\.(mp3|wav|m4a|aac|flac|ogg))[\"']",
                Pattern.CASE_INSENSITIVE
        );

        Matcher matcher = audioPattern.matcher(html);
        while (matcher.find()) {
            String audioUrl = matcher.group(1);
            String fullUrl = buildFullUrl(audioUrl, baseUrl);

            if (isValidAudioUrl(fullUrl)) {
                outFile.write(fullUrl + "\r\n");
                System.out.println("Найдена: " + getShortUrl(fullUrl));
            }
        }
    }

    private static String buildFullUrl(String foundUrl, String baseUrl) {
        try {
            if (foundUrl.startsWith("http")) {
                return foundUrl;
            } else if (foundUrl.startsWith("//")) {
                return "https:" + foundUrl;
            } else if (foundUrl.startsWith("/")) {
                URL base = new URL(baseUrl);
                return base.getProtocol() + "://" + base.getHost() + foundUrl;
            } else {
                URL base = new URL(baseUrl);
                String path = base.getPath();
                if (path.contains("/")) {
                    path = path.substring(0, path.lastIndexOf('/') + 1);
                } else {
                    path = "/";
                }
                return base.getProtocol() + "://" + base.getHost() + path + foundUrl;
            }
        } catch (Exception ex) {
            return foundUrl;
        }
    }

    private static boolean isValidAudioUrl(String url) {
        return url.toLowerCase().matches(".*\\.(mp3|wav|m4a|aac|flac|ogg)(\\?.*)?$");
    }

    private static void downloadMusicFiles() {
        int successCount = 0;
        int totalCount = 0;

        try (BufferedReader musicFile = new BufferedReader(new FileReader(OUT_FILE_TXT))) {
            String musicUrl;
            while ((musicUrl = musicFile.readLine()) != null) {
                if (musicUrl.trim().isEmpty()) continue;

                totalCount++;
                if (downloadSingleFile(musicUrl, totalCount)) {
                    successCount++;
                }
            }
        } catch (IOException ex) {
            System.err.println("Ошибка чтения файла ссылок: " + ex.getMessage());
        }

        System.out.println("Скачивание завершено! Успешно: " + successCount + "/" + totalCount);

        if (successCount > 0) {
            String firstTrack = PATH_TO_MUSIC + "track_001.mp3";
            playMusic(firstTrack);
        }
    }

    private static boolean downloadSingleFile(String musicUrl, int fileNumber) {
        try {
            String extension = getExtensionFromUrl(musicUrl);
            String fileName = PATH_TO_MUSIC + String.format("track_%03d%s", fileNumber, extension);
            downloadUsingNIO(musicUrl, fileName);
            System.out.println("Скачан [" + fileNumber + "]: " + getShortUrl(musicUrl));
            Thread.sleep(300);
            return true;

        } catch (Exception ex) {
            System.out.println("Ошибка [" + fileNumber + "]: " + ex.getMessage());
            return false;
        }
    }

    private static String getExtensionFromUrl(String url) {
        int i = url.lastIndexOf('.');
        if (i > 0 && i < url.length() - 1) {
            return url.substring(i);
        }
        return ".mp3";
    }

    private static String getShortUrl(String url) {
        return url.length() > 50 ? url.substring(0, 47) + "..." : url;
    }

    private static void downloadUsingNIO(String strUrl, String file) throws IOException {
        URL url = new URL(strUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");

        ReadableByteChannel byteChannel = Channels.newChannel(connection.getInputStream());
        try (FileOutputStream stream = new FileOutputStream(file)) {
            stream.getChannel().transferFrom(byteChannel, 0, Long.MAX_VALUE);
        }
        byteChannel.close();
    }

    private static void playMusic(String filePath) {
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                System.out.println("Файл для воспроизведения не найден: " + filePath);
                return;
            }

            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file);
                System.out.println("Воспроизведение: " + file.getName());
            } else {
                System.out.println("Автозапуск не поддерживается на этой системе.");
            }
        } catch (Exception ex) {
            System.out.println("Ошибка при запуске плеера: " + ex.getMessage());
        }
    }
}


