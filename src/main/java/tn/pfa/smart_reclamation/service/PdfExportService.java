package tn.pfa.smart_reclamation.service;

import java.awt.Color;
import java.io.*;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.springframework.stereotype.Service;

@Service
public class PdfExportService {
    private static final Color NAVY=new Color(17,48,84), BLUE=new Color(18,101,172),
            LIGHT=new Color(234,245,251), TEAL=new Color(8,119,110);

    private static class Page implements AutoCloseable {
        private final PDPageContentStream canvas;
        private final PDFont plain,bold;
        int y=662;
        Page(PDDocument doc,ReportService.Report r,PDFont plain,PDFont bold) throws IOException {
            this.plain=plain;
            this.bold=bold;
            var page=new PDPage(PDRectangle.A4);
            doc.addPage(page);
            canvas=new PDPageContentStream(doc,page);
            box(744,98,NAVY);
            text(42,803,12,bold,Color.WHITE,"SMART RÉCLAMATION     /     PROJET UNIVERSITAIRE PFA – TUNISIE TELECOM");
            text(42,765,23,bold,Color.WHITE,r.title());
            text(42,721,11,bold,BLUE,r.from()+" au "+r.to()+"     |     Généré le "+r.generated().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
            text(42,701,9,plain,NAVY,r.filters());
            text(42,680,9,bold,TEAL,r.observation());
            text(42,30,9,plain,NAVY,"Document universitaire non officiel    /    Usage interne");
            text(488,30,9,bold,BLUE,"Page "+doc.getNumberOfPages());
        }
        void box(int bottom,int height,Color color) throws IOException {
            canvas.setNonStrokingColor(color);
            canvas.addRect(32,bottom,531,height);
            canvas.fill();
        }
        void text(int x,int at,float size,PDFont font,Color color,String value) throws IOException {
            canvas.beginText();
            canvas.setFont(font,size);
            canvas.setNonStrokingColor(color);
            canvas.newLineAtOffset(x,at);
            canvas.showText(value);
            canvas.endText();
        }
        void line(List<?> values,boolean header,boolean shade) throws IOException {
            if(header||shade)box(y-17,19,header?BLUE:LIGHT);
            var format=NumberFormat.getNumberInstance(Locale.FRANCE);
            format.setMaximumFractionDigits(2);
            int width=530/values.size();
            var font=header?bold:plain;
            for(int i=0;i<values.size();i++) {
                var v=values.get(i);
                String str=v==null?"N/A":v.toString();
                if(v instanceof Number n)str=("Taux de résolution".equals(values.get(0))
                    ?format.format(n.doubleValue()*100)+" %":format.format(n)).replace('\u202f',' ');
                float size=Math.min(10,(width-12)*1000f/Math.max(1,font.getStringWidth(str)));
                text(42+i*width,y-11,size,font,header?Color.WHITE:NAVY,str);
            }
            y-=19;
        }
        public void close() throws IOException {canvas.close();}
    }

    public byte[] export(ReportService.Report r) throws IOException {
        try(var doc=new PDDocument(); var out=new ByteArrayOutputStream()) {
            var plain=new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            var bold=new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            Page page=new Page(doc,r,plain,bold);
            try {
                for(var section:r.sections()) {
                    int index=0;
                    do {
                        if(page.y<125) {
                            page.close();
                            page=new Page(doc,r,plain,bold);
                        }
                        page.text(42,page.y-12,12,bold,NAVY,section.name()+(index>0?" (suite)":""));
                        page.y-=24;
                        page.line(section.headers(),true,false);
                        if(section.rows().isEmpty())page.line(List.of("Aucune donnée"),false,true);
                        while(index<section.rows().size() && page.y>=72) {
                            page.line(section.rows().get(index),false,index%2==0);
                            index++;
                        }
                        page.y-=10;
                    } while(index<section.rows().size());
                }
            } finally {page.close();}
            doc.save(out);
            return out.toByteArray();
        }
    }
}