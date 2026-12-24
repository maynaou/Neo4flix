package com.example.user_service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

public class GenerateKayPair {
    public static void main(String[] args) throws NoSuchAlgorithmException, IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: GenerateKayPair <user-service-certs-dir> <api-gateway-certs-dir>");
        }

        var keyPair = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        Path userCerts = Path.of(args[0]);
        Path gatewayCerts = Path.of(args[1]);
        Files.createDirectories(userCerts);
        Files.createDirectories(gatewayCerts);

        String publicKey = toPem("PUBLIC KEY", keyPair.getPublic().getEncoded());
        Files.writeString(userCerts.resolve("pub.pem"), publicKey);
        Files.writeString(userCerts.resolve("pri.pem"), toPem("PRIVATE KEY", keyPair.getPrivate().getEncoded()));
        Files.writeString(gatewayCerts.resolve("pub.pem"), publicKey);
    }

    private static String toPem(String type, byte[] encoded) {
        String body = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(encoded);
        return "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n";
    }
}
