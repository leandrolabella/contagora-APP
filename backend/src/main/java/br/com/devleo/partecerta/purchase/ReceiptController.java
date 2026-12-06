package br.com.devleo.partecerta.purchase;

import java.nio.charset.StandardCharsets;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import br.com.devleo.partecerta.purchase.PurchaseDtos.ReceiptInfo;
import br.com.devleo.partecerta.security.AuthenticatedUser;

/** Comprovante da compra: enviar (multipart, campo "file"), abrir e remover. */
@RestController
@RequestMapping("/api/v1/purchases/{purchaseId}/receipt")
public class ReceiptController {

    private final ReceiptService receiptService;

    public ReceiptController(ReceiptService receiptService) {
        this.receiptService = receiptService;
    }

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ReceiptInfo upload(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long purchaseId,
            @RequestParam("file") MultipartFile file) {
        return receiptService.attach(me.id(), purchaseId, file);
    }

    /**
     * Abre o arquivo no navegador (inline). O Content-Type é sempre um dos 4 tipos conferidos no envio, e o
     * nosniff (padrão do Spring Security) impede o navegador de "adivinhar" outro tipo.
     */
    @GetMapping
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal AuthenticatedUser me,
            @PathVariable Long purchaseId) {
        PurchaseReceipt receipt = receiptService.get(me.id(), purchaseId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(receipt.getContentType()));
        headers.setContentDisposition(ContentDisposition.inline()
                .filename(receipt.getFileName(), StandardCharsets.UTF_8).build());
        headers.setCacheControl(CacheControl.noStore().cachePrivate());
        if (receipt.getContentType().startsWith("image/")) {
            headers.set("Content-Security-Policy", "default-src 'none'; img-src 'self'; style-src 'unsafe-inline'");
        }
        return new ResponseEntity<>(receipt.getData(), headers, HttpStatus.OK);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long purchaseId) {
        receiptService.remove(me.id(), purchaseId);
    }
}
