package tn.pfa.smart_reclamation.service;

import java.io.*;
import java.time.LocalDate;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
public class ExcelExportService {
    public byte[] export(ReportService.Report report) throws IOException {
        try(var book=new XSSFWorkbook();var out=new ByteArrayOutputStream()) {
            var header=book.createCellStyle();
            var font=book.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            header.setFont(font);
            header.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            var date=book.createCellStyle();
            date.setDataFormat(book.createDataFormat().getFormat("dd/mm/yyyy"));
            var number=book.createCellStyle();
            number.setDataFormat(book.createDataFormat().getFormat("#,##0.##"));
            var rate=book.createCellStyle();
            rate.setDataFormat(book.createDataFormat().getFormat("0.00%"));
            for(var section:report.sections()) {
                var sheet=book.createSheet(section.name());
                String[] meta={"Smart Réclamation   /   "+report.title(),report.from()+" au "+report.to()+"   |   "+report.generated(),
                        report.filters(),report.observation()};
                for(int i=0;i<meta.length;i++) {
                    var c=sheet.createRow(i).createCell(0);
                    c.setCellValue(meta[i]);
                    sheet.addMergedRegion(new CellRangeAddress(i,i,0,4));
                    if(i==0)c.setCellStyle(header);
                }
                var labels=sheet.createRow(4);
                for(int i=0;i<section.headers().size();i++) {
                    sheet.setColumnWidth(i,(i==0?36:20)*256);
                    var cell=labels.createCell(i);
                    cell.setCellValue(section.headers().get(i));
                    cell.setCellStyle(header);
                }
                int pos=5;
                for(var values:section.rows()) {
                    var row=sheet.createRow(pos++);
                    for(int i=0;i<values.size();i++) {
                        var cell=row.createCell(i);
                        var v=values.get(i);
                        if(v instanceof Number n) {
                            cell.setCellValue(n.doubleValue());
                            if("Taux de résolution".equals(values.get(0)))cell.setCellStyle(rate);
                            else if(n.doubleValue()!=n.longValue())cell.setCellStyle(number);
                        } else if(v instanceof LocalDate d) {
                            cell.setCellValue(d);
                            cell.setCellStyle(date);
                        } else cell.setCellValue(v==null?"N/A":v.toString()); // Explicit string, never a formula
                    }
                }
                sheet.createFreezePane(0,5);
                sheet.setAutoFilter(new CellRangeAddress(4,pos-1,0,section.headers().size()-1));
            }
            book.write(out);
            return out.toByteArray();
        }
    }
}