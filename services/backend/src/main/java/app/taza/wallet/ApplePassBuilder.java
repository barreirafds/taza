package app.taza.wallet;

import app.taza.config.TazaProperties;
import app.taza.domain.WalletDeviceRegistrationEntity;
import app.taza.wallet.WalletService.PassSnapshot;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ApplePassBuilder {

    private final JsonMapper json = JsonMapper.builder().build();

    public byte[] signedPackage(PassSnapshot snapshot) {
        try {
            Map<String, byte[]> files = new LinkedHashMap<>();
            files.put("pass.json", json.writeValueAsBytes(passJson(snapshot)));
            files.put("icon.png", icon(snapshot.designColor("backgroundColor", "#183D35")));
            files.put("icon@2x.png", files.get("icon.png"));
            files.put("logo.png", files.get("icon.png"));
            byte[] manifest = manifest(files);
            byte[] signature = sign(manifest, snapshot.properties().apple());
            files.put("manifest.json", manifest);
            files.put("signature", signature);
            return zipStored(files);
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Apple Wallet pass could not be signed.", exception);
        }
    }

    public void notifyDevices(TazaProperties.Apple apple, List<WalletDeviceRegistrationEntity> registrations) {
        if (registrations.isEmpty() || apple.passTypeId() == null || apple.passTypeId().isBlank()) {
            return;
        }
        try {
            SSLContext context = ssl(apple);
            java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder().sslContext(context).version(java.net.http.HttpClient.Version.HTTP_2).build();
            for (WalletDeviceRegistrationEntity registration : registrations) {
                if (registration.getPushToken() == null || registration.getPushToken().isBlank()) {
                    continue;
                }
                java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                        .uri(java.net.URI.create("https://api.push.apple.com/3/device/" + registration.getPushToken()))
                        .header("apns-topic", apple.passTypeId())
                        .POST(java.net.http.HttpRequest.BodyPublishers.ofString("{}"))
                        .build();
                client.send(request, java.net.http.HttpResponse.BodyHandlers.discarding());
            }
        } catch (Exception exception) {
            throw new IllegalStateException("APNs pass update failed.", exception);
        }
    }

    private SSLContext ssl(TazaProperties.Apple apple) throws Exception {
        KeyStore keyStore = keyStore(apple);
        KeyManagerFactory factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        factory.init(keyStore, apple.certificatePassword().toCharArray());
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(factory.getKeyManagers(), null, null);
        return context;
    }

    private byte[] sign(byte[] manifest, TazaProperties.Apple apple) throws Exception {
        KeyStore keyStore = keyStore(apple);
        String alias = keyStore.aliases().nextElement();
        PrivateKey key = (PrivateKey) keyStore.getKey(alias, apple.certificatePassword().toCharArray());
        X509Certificate certificate = (X509Certificate) keyStore.getCertificate(alias);
        X509Certificate wwdr;
        try (InputStream input = Files.newInputStream(Path.of(apple.wwdrCertificatePath()))) {
            wwdr = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(input);
        }
        var signer = new JcaContentSignerBuilder("SHA256withRSA").build(key);
        CMSSignedDataGenerator generator = new CMSSignedDataGenerator();
        generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().build()).build(signer, certificate));
        generator.addCertificates(new JcaCertStore(List.of(certificate, wwdr)));
        CMSSignedData signed = generator.generate(new CMSProcessableByteArray(manifest), false);
        return signed.getEncoded();
    }

    private KeyStore keyStore(TazaProperties.Apple apple) throws Exception {
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (InputStream input = Files.newInputStream(Path.of(apple.certificatePath()))) {
            keyStore.load(input, apple.certificatePassword().toCharArray());
        }
        return keyStore;
    }

    private Map<String, Object> passJson(PassSnapshot snapshot) {
        TazaProperties.Apple apple = snapshot.properties().apple();
        Map<String, Object> barcode = Map.of(
                "format", "PKBarcodeFormatQR",
                "message", snapshot.customer().getPublicCode(),
                "messageEncoding", "iso-8859-1");
        Map<String, Object> pass = new LinkedHashMap<>();
        pass.put("formatVersion", 1);
        pass.put("passTypeIdentifier", apple.passTypeId());
        pass.put("serialNumber", snapshot.pass().getSerialNumber());
        pass.put("teamIdentifier", apple.teamId());
        pass.put("organizationName", snapshot.business().getName());
        pass.put("description", snapshot.program().getName());
        pass.put("logoText", snapshot.business().getName());
        pass.put("foregroundColor", rgb(snapshot.designColor("foregroundColor", "#FFFFFF")));
        pass.put("backgroundColor", rgb(snapshot.designColor("backgroundColor", "#183D35")));
        pass.put("labelColor", rgb(snapshot.designColor("labelColor", "#E9EFEC")));
        pass.put("barcode", barcode);
        pass.put("barcodes", List.of(barcode));
        pass.put("authenticationToken", snapshot.pass().getAuthenticationToken());
        pass.put("webServiceURL", apple.webServiceUrl());
        String progress = snapshot.card().getStampBalance() + "/" + snapshot.program().getStampsRequired();
        pass.put("storeCard", Map.of(
                "headerFields", List.of(Map.of("key", "stamps", "label", "Stamps", "value", progress)),
                "primaryFields", List.of(Map.of("key", "reward", "label", "Reward", "value", snapshot.program().getRewardName())),
                "secondaryFields", List.of(Map.of("key", "progress", "label", "Progress", "value", snapshot.card().getStampBalance() + " of " + snapshot.program().getStampsRequired())),
                "backFields", List.of(Map.of("key", "terms", "label", "Terms", "value", snapshot.program().getTerms() == null ? "" : snapshot.program().getTerms()))));
        return pass;
    }

    private byte[] manifest(Map<String, byte[]> files) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        Map<String, String> hashes = new LinkedHashMap<>();
        for (Map.Entry<String, byte[]> file : files.entrySet()) {
            hashes.put(file.getKey(), HexFormat.of().formatHex(digest.digest(file.getValue())));
            digest.reset();
        }
        return json.writeValueAsBytes(hashes);
    }

    private byte[] zipStored(Map<String, byte[]> files) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            for (Map.Entry<String, byte[]> file : files.entrySet()) {
                ZipEntry entry = new ZipEntry(file.getKey());
                entry.setMethod(ZipEntry.STORED);
                entry.setSize(file.getValue().length);
                CRC32 crc = new CRC32();
                crc.update(file.getValue());
                entry.setCrc(crc.getValue());
                zip.putNextEntry(entry);
                zip.write(file.getValue());
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }

    private byte[] icon(String hex) throws Exception {
        BufferedImage image = new BufferedImage(58, 58, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.decode(hex));
        graphics.fillRect(0, 0, 58, 58);
        graphics.dispose();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static String rgb(String hex) {
        String value = hex.startsWith("#") ? hex.substring(1) : hex;
        if (value.length() != 6) {
            return "rgb(24, 61, 53)";
        }
        int color = Integer.parseInt(value, 16);
        return "rgb(" + ((color >> 16) & 255) + ", " + ((color >> 8) & 255) + ", " + (color & 255) + ")";
    }
}
