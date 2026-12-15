package cl.unijud.poc.shareds.cryptography;

import java.security.GeneralSecurityException;

import javax.crypto.SecretKey;

interface KeyProvider {
    String activeVersion() throws GeneralSecurityException;

    byte[] wrap(String version, SecretKey dataKey) throws GeneralSecurityException;

    SecretKey unwrap(String version, byte[] wrappedDataKey) throws GeneralSecurityException;
}
