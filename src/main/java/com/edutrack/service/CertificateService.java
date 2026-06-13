package com.edutrack.service;

import com.edutrack.domain.entity.Enrollment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CertificateService {

    @Value("${app.certificate.output-dir:./certificates}")
    private String outputDir;

    public String generateCertificateCode(Enrollment enrollment) {
        return "CERT-" + enrollment.getCourse().getId().toString().substring(0, 8).toUpperCase()
                + "-" + enrollment.getStudent().getId().toString().substring(0, 8).toUpperCase()
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    public String generateCertificatePdf(Enrollment enrollment) {
        File dir = new File(outputDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        String filename = "certificate-" + enrollment.getId() + ".pdf";
        String filePath = outputDir + File.separator + filename;

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            page.setRotation(90);
            document.addPage(page);

            float pageWidth = PDRectangle.A4.getHeight();
            float pageHeight = PDRectangle.A4.getWidth();

            try (PDPageContentStream cs = new PDPageContentStream(document, page,
                    PDPageContentStream.AppendMode.OVERWRITE, false)) {

                // Transform for landscape orientation
                cs.transform(new org.apache.pdfbox.util.Matrix(0, 1, -1, 0, pageHeight, 0));

                // Background
                cs.setNonStrokingColor(0.97f, 0.97f, 0.97f);
                cs.addRect(0, 0, pageWidth, pageHeight);
                cs.fill();

                // Border
                cs.setStrokingColor(0.2f, 0.4f, 0.8f);
                cs.setLineWidth(4);
                cs.addRect(20, 20, pageWidth - 40, pageHeight - 40);
                cs.stroke();

                // Title
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 36);
                cs.setNonStrokingColor(0.1f, 0.2f, 0.6f);
                float titleWidth = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
                        .getStringWidth("CERTIFICATE OF COMPLETION") / 1000 * 36;
                cs.newLineAtOffset((pageWidth - titleWidth) / 2, pageHeight - 100);
                cs.showText("CERTIFICATE OF COMPLETION");
                cs.endText();

                // Subtitle
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 16);
                cs.setNonStrokingColor(0.4f, 0.4f, 0.4f);
                String subtitle = "This is to certify that";
                float subtitleWidth = new PDType1Font(Standard14Fonts.FontName.HELVETICA)
                        .getStringWidth(subtitle) / 1000 * 16;
                cs.newLineAtOffset((pageWidth - subtitleWidth) / 2, pageHeight - 160);
                cs.showText(subtitle);
                cs.endText();

                // Student Name
                String studentName = enrollment.getStudent().getFullName();
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD_OBLIQUE), 28);
                cs.setNonStrokingColor(0.1f, 0.1f, 0.1f);
                float nameWidth = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD_OBLIQUE)
                        .getStringWidth(studentName) / 1000 * 28;
                cs.newLineAtOffset((pageWidth - nameWidth) / 2, pageHeight - 210);
                cs.showText(studentName);
                cs.endText();

                // Course text
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 16);
                cs.setNonStrokingColor(0.4f, 0.4f, 0.4f);
                String courseLabel = "has successfully completed the course";
                float courseLabelWidth = new PDType1Font(Standard14Fonts.FontName.HELVETICA)
                        .getStringWidth(courseLabel) / 1000 * 16;
                cs.newLineAtOffset((pageWidth - courseLabelWidth) / 2, pageHeight - 260);
                cs.showText(courseLabel);
                cs.endText();

                // Course Name
                String courseName = enrollment.getCourse().getTitle();
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 22);
                cs.setNonStrokingColor(0.1f, 0.2f, 0.6f);
                float courseNameWidth = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
                        .getStringWidth(courseName) / 1000 * 22;
                cs.newLineAtOffset((pageWidth - courseNameWidth) / 2, pageHeight - 300);
                cs.showText(courseName);
                cs.endText();

                // Date
                String dateStr = "Issued on: " + LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern("MMMM dd, yyyy"));
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 14);
                cs.setNonStrokingColor(0.5f, 0.5f, 0.5f);
                float dateWidth = new PDType1Font(Standard14Fonts.FontName.HELVETICA)
                        .getStringWidth(dateStr) / 1000 * 14;
                cs.newLineAtOffset((pageWidth - dateWidth) / 2, pageHeight - 360);
                cs.showText(dateStr);
                cs.endText();

                // Certificate code
                String certCode = enrollment.getCertificateCode() != null
                        ? "Certificate ID: " + enrollment.getCertificateCode()
                        : "";
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
                cs.setNonStrokingColor(0.6f, 0.6f, 0.6f);
                cs.newLineAtOffset(40, 50);
                cs.showText(certCode);
                cs.endText();

                // EduTrack branding
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 12);
                cs.setNonStrokingColor(0.2f, 0.4f, 0.8f);
                cs.newLineAtOffset(pageWidth - 150, 50);
                cs.showText("EduTrack Platform");
                cs.endText();
            }

            document.save(filePath);
            log.info("Certificate PDF generated: {}", filePath);
            return "/certificates/" + filename;

        } catch (IOException e) {
            log.error("Failed to generate certificate PDF", e);
            return "/certificates/error-" + enrollment.getId();
        }
    }

    public File getCertificateFile(String enrollmentId) {
        return new File(outputDir + File.separator + "certificate-" + enrollmentId + ".pdf");
    }
}
