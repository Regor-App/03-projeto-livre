package app.regor.desktop;

import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

final class PhotoCodec {
    private static final int MAX_BYTES = 210000;
    private PhotoCodec() {}

    static String encode(Path path) throws IOException {
        if (Files.size(path) > 20_000_000) throw new IOException("Escolha uma imagem de até 20 MB.");
        try (var file = Files.newInputStream(path); var stream = new MemoryCacheImageInputStream(file)) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException("Formato de imagem inválido.");
            var reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w <= 0 || h <= 0 || (long)w * h > 40_000_000L)
                    throw new IOException("Imagem grande demais.");
                var param = reader.getDefaultReadParam();
                int sample = Math.max(1, Math.max(w,h) / 960);
                param.setSourceSubsampling(sample, sample, 0, 0);
                var source = reader.read(0, param);
                double scale = Math.min(1, 900.0 / Math.max(source.getWidth(), source.getHeight()));
                var image = new BufferedImage(Math.max(1, (int)(source.getWidth()*scale)),
                    Math.max(1, (int)(source.getHeight()*scale)), BufferedImage.TYPE_INT_RGB);
                var graphics = image.createGraphics();
                try {
                    graphics.setColor(Color.WHITE);
                    graphics.fillRect(0,0,image.getWidth(),image.getHeight());
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    graphics.drawImage(source,0,0,image.getWidth(),image.getHeight(),null);
                } finally { graphics.dispose(); }
                for (float quality : new float[]{0.82f, 0.65f, 0.45f, 0.28f}) {
                    var bytes = new ByteArrayOutputStream();
                    var writers = ImageIO.getImageWritersByFormatName("jpeg");
                    if (!writers.hasNext()) throw new IOException("JPEG indisponível.");
                    var writer = writers.next();
                    try (var output = new MemoryCacheImageOutputStream(bytes)) {
                        writer.setOutput(output);
                        var options = writer.getDefaultWriteParam();
                        options.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                        options.setCompressionQuality(quality);
                        writer.write(null,new javax.imageio.IIOImage(image,null,null),options);
                        output.flush();
                    } finally { writer.dispose(); }
                    if (bytes.size() <= MAX_BYTES) return Base64.getEncoder().encodeToString(bytes.toByteArray());
                }
                throw new IOException("Escolha uma imagem menor.");
            } finally { reader.dispose(); }
        }
    }

    static byte[] validated(String encoded) throws IOException {
        if (encoded == null || encoded.length() > 280000) throw new IOException("Foto inválida.");
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(encoded); }
        catch (IllegalArgumentException error) { throw new IOException("Foto inválida."); }
        if (bytes.length < 4 || bytes.length > MAX_BYTES || (bytes[0]&255)!=255 || (bytes[1]&255)!=216)
            throw new IOException("Foto inválida.");
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException("Foto inválida.");
            var reader = readers.next();
            try {
                reader.setInput(stream,true,true);
                int w=reader.getWidth(0), h=reader.getHeight(0);
                if (w<=0 || h<=0 || w>1200 || h>1200) throw new IOException("Foto inválida.");
            } finally { reader.dispose(); }
        }
        return bytes;
    }
}
