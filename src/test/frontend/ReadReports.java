import java.io.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

class ReadReports {
    public static void main(String[] args) throws Exception {
        for(File file:new File(System.getenv().getOrDefault("REPORT_DIR","docs/demo")).listFiles((dir,name)->name.endsWith(".xlsx"))) {
            try(var book=new XSSFWorkbook(file);var pdf=Loader.loadPDF(new File(file.getPath().replace(".xlsx",".pdf")))) {
                var cell=book.getSheet("Synthèse").getRow(5).getCell(1);
                var value=(long)cell.getNumericCellValue();
                String text=new PDFTextStripper().getText(pdf);
                if(!text.contains("Synthèse") || !text.replace(" ","").contains(""+value))
                    throw new IOException("Synthèse incohérente");
                System.out.println(file+" feuilles="+book.getNumberOfSheets()+" pages="+pdf.getNumberOfPages()+" total="+value);
            }
        }
    }
}