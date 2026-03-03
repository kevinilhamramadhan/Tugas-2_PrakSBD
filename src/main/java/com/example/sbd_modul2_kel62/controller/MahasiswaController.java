package com.example.sbd_modul2_kel62.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.sbd_modul2_kel62.model.IrsDetail;
import com.example.sbd_modul2_kel62.model.MataKuliah;
import com.example.sbd_modul2_kel62.model.Mahasiswa;

@Controller
public class MahasiswaController {

        @Autowired
        private JdbcTemplate jdbcTemplate;

        // RowMapper eksplisit untuk Mahasiswa
        private final RowMapper<Mahasiswa> mahasiswaRowMapper = (rs, rowNum) -> {
                Mahasiswa m = new Mahasiswa();
                m.setNim(rs.getString("NIM"));
                m.setNama(rs.getString("NAMA"));
                m.setAngkatan(rs.getString("ANGKATAN"));
                m.setGender(rs.getString("GENDER"));
                return m;
        };

        // RowMapper eksplisit untuk MataKuliah
        private final RowMapper<MataKuliah> mataKuliahRowMapper = (rs, rowNum) -> {
                MataKuliah mk = new MataKuliah();
                mk.setMatkulId(rs.getString("MATKUL_ID"));
                mk.setMatkulNama(rs.getString("MATKUL_NAMA"));
                mk.setSks(rs.getInt("SKS"));
                mk.setHari(rs.getString("HARI"));
                return mk;
        };

        // RowMapper eksplisit untuk IrsDetail
        private final RowMapper<IrsDetail> irsDetailRowMapper = (rs, rowNum) -> {
                IrsDetail i = new IrsDetail();
                i.setIrsId(rs.getString("IRS_ID"));
                i.setMatkulId(rs.getString("MATKUL_ID"));
                i.setMatkulNama(rs.getString("MATKUL_NAMA"));
                i.setSks(rs.getInt("SKS"));
                i.setHari(rs.getString("HARI"));
                i.setNim(rs.getString("NIM"));
                i.setStatus(rs.getString("STATUS"));
                return i;
        };

        // Helper: generate IRS_ID dengan format IRS001, IRS002, dst.
        private String generateIrsId() {
                try {
                        String lastId = jdbcTemplate.queryForObject(
                                        "SELECT MAX(IRS_ID) FROM IRS WHERE REGEXP_LIKE(IRS_ID, '^IRS[0-9]+$')",
                                        String.class);
                        if (lastId != null) {
                                int lastNum = Integer.parseInt(lastId.substring(3));
                                return String.format("IRS%03d", lastNum + 1);
                        }
                } catch (Exception ignored) {
                }
                return "IRS001";
        }

        // ===========================
        // INDEX + SEARCH + PAGINATION
        // ===========================
        @GetMapping("/")
        public String index(Model model,
                        @RequestParam(value = "keyword", required = false) String keyword,
                        @RequestParam(value = "sort", defaultValue = "terbaru") String sort,
                        @RequestParam(value = "page", defaultValue = "1") int page) {

                if (page < 1)
                        page = 1;

                int pageSize = 10;
                int offset = (page - 1) * pageSize;

                String orderClause = "terlama".equalsIgnoreCase(sort) ? "created_at ASC" : "created_at DESC";

                String sqlCount;
                String sqlData;
                List<Mahasiswa> mahasiswa;
                int totalItems;

                try {
                        if (keyword != null && !keyword.isEmpty()) {
                                String search = "%" + keyword.toLowerCase() + "%";

                                sqlCount = "SELECT COUNT(*) FROM mahasiswa WHERE LOWER(nim) LIKE ? OR LOWER(nama) LIKE ? "
                                                +
                                                "OR LOWER(angkatan) LIKE ? OR LOWER(gender) LIKE ?";
                                totalItems = jdbcTemplate.queryForObject(sqlCount, Integer.class,
                                                search, search, search, search);

                                sqlData = "SELECT nim, nama, angkatan, gender FROM mahasiswa WHERE LOWER(nim) LIKE ? OR LOWER(nama) LIKE ? "
                                                +
                                                "OR LOWER(angkatan) LIKE ? OR LOWER(gender) LIKE ? " +
                                                "ORDER BY " + orderClause + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

                                mahasiswa = jdbcTemplate.query(sqlData, mahasiswaRowMapper,
                                                search, search, search, search, offset, pageSize);
                        } else {
                                sqlCount = "SELECT COUNT(*) FROM mahasiswa";
                                totalItems = jdbcTemplate.queryForObject(sqlCount, Integer.class);

                                sqlData = "SELECT nim, nama, angkatan, gender FROM mahasiswa ORDER BY " + orderClause +
                                                " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

                                mahasiswa = jdbcTemplate.query(sqlData, mahasiswaRowMapper, offset, pageSize);
                        }

                } catch (Exception e) {

                        totalItems = 0;
                        mahasiswa = List.of();
                }

                int totalPages = (int) Math.ceil((double) totalItems / pageSize);

                model.addAttribute("mahasiswa", mahasiswa);
                model.addAttribute("keyword", keyword);
                model.addAttribute("sort", sort);
                model.addAttribute("currentPage", page);
                model.addAttribute("totalPages", totalPages);
                model.addAttribute("totalItems", totalItems);

                return "index";
        }

        // ===========================
        // ADD MAHASISWA
        // ===========================
        @GetMapping("/add")
        public String addForm(Model model) {
                List<MataKuliah> mataKuliahList = jdbcTemplate.query(
                                "SELECT MATKUL_ID, MATKUL_NAMA, SKS, HARI FROM MATA_KULIAH ORDER BY MATKUL_ID",
                                mataKuliahRowMapper);
                model.addAttribute("mataKuliahList", mataKuliahList);
                return "add";
        }

        @PostMapping("/add")
        public String add(Mahasiswa mahasiswa,
                        @RequestParam(value = "matkulIds", required = false) List<String> matkulIds,
                        RedirectAttributes redirectAttributes) {

                try {
                        // Cek NIM sudah terdaftar
                        Integer nimCount = jdbcTemplate.queryForObject(
                                        "SELECT COUNT(*) FROM mahasiswa WHERE nim = ?",
                                        Integer.class, mahasiswa.getNim());

                        if (nimCount != null && nimCount > 0) {
                                redirectAttributes.addFlashAttribute("errorMessage",
                                                "Gagal! NIM " + mahasiswa.getNim() + " sudah terdaftar.");
                                return "redirect:/add";
                        }

                        // Insert mahasiswa
                        jdbcTemplate.update(
                                        "INSERT INTO mahasiswa (nim, nama, angkatan, gender) VALUES (?, ?, ?, ?)",
                                        mahasiswa.getNim(), mahasiswa.getNama(),
                                        mahasiswa.getAngkatan(), mahasiswa.getGender());

                        // Insert IRS untuk setiap mata kuliah yang dipilih
                        if (matkulIds != null && !matkulIds.isEmpty()) {
                                for (String matkulId : matkulIds) {
                                        String irsId = generateIrsId();
                                        jdbcTemplate.update(
                                                        "INSERT INTO IRS (IRS_ID, MATKUL_ID, NIM, STATUS) VALUES (?, ?, ?, ?)",
                                                        irsId, matkulId, mahasiswa.getNim(), "lulus");
                                }
                        }

                        redirectAttributes.addFlashAttribute("successMessage",
                                        "Mahasiswa berhasil ditambahkan!");

                } catch (Exception e) {

                        redirectAttributes.addFlashAttribute("errorMessage",
                                        "Gagal menambahkan mahasiswa: " + e.getMessage());
                        return "redirect:/add";
                }

                return "redirect:/";
        }

        // ===========================
        // EDIT MAHASISWA
        // ===========================
        @GetMapping("/edit/{nim}")
        public String editForm(@PathVariable("nim") String nim,
                        Model model,
                        RedirectAttributes redirectAttributes) {

                try {
                        // Ambil data mahasiswa
                        Mahasiswa mahasiswa = jdbcTemplate.queryForObject(
                                        "SELECT nim, nama, angkatan, gender FROM mahasiswa WHERE nim = ?",
                                        mahasiswaRowMapper, nim);

                        // Ambil semua mata kuliah
                        List<MataKuliah> mataKuliahList = jdbcTemplate.query(
                                        "SELECT MATKUL_ID, MATKUL_NAMA, SKS, HARI FROM MATA_KULIAH ORDER BY MATKUL_ID",
                                        mataKuliahRowMapper);

                        // Ambil MATKUL_ID yang sudah diikuti mahasiswa ini
                        List<String> enrolledIds = jdbcTemplate.query(
                                        "SELECT MATKUL_ID FROM IRS WHERE NIM = ?",
                                        (rs, rowNum) -> rs.getString("MATKUL_ID"),
                                        nim);

                        model.addAttribute("mahasiswa", mahasiswa);
                        model.addAttribute("mataKuliahList", mataKuliahList);
                        model.addAttribute("enrolledIds", enrolledIds);
                        return "edit";

                } catch (EmptyResultDataAccessException e) {
                        redirectAttributes.addFlashAttribute("errorMessage",
                                        "Data mahasiswa dengan NIM " + nim + " tidak ditemukan!");
                        return "redirect:/";
                }
        }

        @PostMapping("/edit")
        public String edit(Mahasiswa mahasiswa,
                        @RequestParam(value = "matkulIds", required = false) List<String> matkulIds,
                        RedirectAttributes redirectAttributes) {

                try {
                        // Update data mahasiswa
                        int rowsAffected = jdbcTemplate.update(
                                        "UPDATE mahasiswa SET nama = ?, angkatan = ?, gender = ? WHERE nim = ?",
                                        mahasiswa.getNama(), mahasiswa.getAngkatan(),
                                        mahasiswa.getGender(), mahasiswa.getNim());

                        if (rowsAffected == 0) {
                                redirectAttributes.addFlashAttribute("errorMessage",
                                                "Gagal memperbarui! NIM tidak ditemukan.");
                                return "redirect:/";
                        }

                        // Hapus semua IRS lama untuk mahasiswa ini
                        jdbcTemplate.update("DELETE FROM IRS WHERE NIM = ?", mahasiswa.getNim());

                        // Insert IRS baru untuk mata kuliah yang dipilih
                        if (matkulIds != null && !matkulIds.isEmpty()) {
                                for (String matkulId : matkulIds) {
                                        String irsId = generateIrsId();
                                        jdbcTemplate.update(
                                                        "INSERT INTO IRS (IRS_ID, MATKUL_ID, NIM, STATUS) VALUES (?, ?, ?, ?)",
                                                        irsId, matkulId, mahasiswa.getNim(), "lulus");
                                }
                        }

                        redirectAttributes.addFlashAttribute("successMessage",
                                        "Data mahasiswa berhasil diperbarui!");

                } catch (Exception e) {

                        redirectAttributes.addFlashAttribute("errorMessage",
                                        "Gagal update mahasiswa: " + e.getMessage());
                }

                return "redirect:/";
        }

        // ===========================
        // DETAIL MAHASISWA
        // ===========================
        @GetMapping("/detail/{nim}")
        public String detail(@PathVariable("nim") String nim,
                        Model model,
                        RedirectAttributes redirectAttributes) {

                String sqlMhs = "SELECT nim, nama, angkatan, gender FROM mahasiswa WHERE nim = ?";

                try {
                        Mahasiswa mahasiswa = jdbcTemplate.queryForObject(sqlMhs, mahasiswaRowMapper, nim);

                        String sqlIrs = "SELECT i.IRS_ID, i.MATKUL_ID, mk.MATKUL_NAMA, mk.SKS, mk.HARI, i.NIM, i.STATUS "
                                        +
                                        "FROM IRS i " +
                                        "JOIN MATA_KULIAH mk ON i.MATKUL_ID = mk.MATKUL_ID " +
                                        "WHERE i.NIM = ?";

                        List<IrsDetail> irs = jdbcTemplate.query(sqlIrs, irsDetailRowMapper, nim);

                        model.addAttribute("mahasiswa", mahasiswa);
                        model.addAttribute("irs", irs);
                        return "detail";

                } catch (EmptyResultDataAccessException e) {
                        redirectAttributes.addFlashAttribute("errorMessage",
                                        "Data mahasiswa dengan NIM " + nim + " tidak ditemukan!");
                        return "redirect:/";
                }
        }

        // ===========================
        // DELETE MAHASISWA
        // ===========================
        @GetMapping("/delete/{nim}")
        public String delete(@PathVariable("nim") String nim,
                        RedirectAttributes redirectAttributes) {

                try {
                        // Hapus IRS terkait dulu (foreign key)
                        jdbcTemplate.update("DELETE FROM IRS WHERE NIM = ?", nim);

                        // Hapus mahasiswa
                        int rowsAffected = jdbcTemplate.update("DELETE FROM mahasiswa WHERE nim = ?", nim);

                        if (rowsAffected == 0) {
                                redirectAttributes.addFlashAttribute("errorMessage",
                                                "Data mahasiswa dengan NIM " + nim + " tidak ditemukan!");
                        } else {
                                redirectAttributes.addFlashAttribute("successMessage",
                                                "Data mahasiswa berhasil dihapus!");
                        }
                } catch (Exception e) {

                        redirectAttributes.addFlashAttribute("errorMessage",
                                        "Gagal menghapus: " + e.getMessage());
                }

                return "redirect:/";
        }
}