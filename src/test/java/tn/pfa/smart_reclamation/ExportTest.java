package tn.pfa.smart_reclamation;

import java.time.*;
import java.util.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.CellType;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import tn.pfa.smart_reclamation.service.*;

class ExportTest {
    private ReportService.Report sample() {
        List<List<?>> rows=new ArrayList<>();
        for(int i=0;i<90;i++)rows.add(List.of("=1+2",i));
        return new ReportService.Report("Réclamations",LocalDate.now(),LocalDate.now(),
            LocalDateTime.now(),"Tous","Clôturées",List.of(new ReportService.Section("Synthèse",List.of("Libellé","Total"),rows)));
    }
    @Test void pages() throws Exception {
        try(var pdf=Loader.loadPDF(new PdfExportService().export(sample()))) {
            assertTrue(pdf.getNumberOfPages()>1);
            String text=new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("Clôturées") && text.contains("Synthèse (suite)") && text.contains("89"));
        }
    }
    @Test void strings() throws Exception {
        try(var book=new XSSFWorkbook(new java.io.ByteArrayInputStream(new ExcelExportService().export(sample())))) {
            var cell=book.getSheet("Synthèse").getRow(5).getCell(0);
            assertEquals(CellType.STRING,cell.getCellType());
            assertEquals("=1+2",cell.getStringCellValue());
        }
    }
}