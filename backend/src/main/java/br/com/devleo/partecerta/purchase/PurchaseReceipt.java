package br.com.devleo.partecerta.purchase;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Comprovante (foto ou PDF) de uma compra, guardado no próprio Postgres. Um por compra. */
@Entity
@Table(name = "purchase_receipt")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PurchaseReceipt {

    @Id
    private Long purchaseId;

    private String fileName;

    private String contentType;

    private int sizeBytes;

    private byte[] data;

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    PurchaseReceipt(Long purchaseId, String fileName, String contentType, byte[] data) {
        this.purchaseId = purchaseId;
        replace(fileName, contentType, data);
    }

    void replace(String fileName, String contentType, byte[] data) {
        this.fileName = fileName;
        this.contentType = contentType;
        this.data = data;
        this.sizeBytes = data.length;
    }
}
