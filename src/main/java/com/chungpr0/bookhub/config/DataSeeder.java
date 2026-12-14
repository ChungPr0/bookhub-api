package com.chungpr0.bookhub.config;

import com.chungpr0.bookhub.common.enums.AccountStatus;
import com.chungpr0.bookhub.common.enums.BookStatus;
import com.chungpr0.bookhub.common.enums.CoverType;
import com.chungpr0.bookhub.common.enums.CustomerTier;
import com.chungpr0.bookhub.common.enums.Gender;
import com.chungpr0.bookhub.common.enums.PointTransactionType;
import com.chungpr0.bookhub.common.enums.ReviewStatus;
import com.chungpr0.bookhub.common.enums.Role;
import com.chungpr0.bookhub.common.util.DateTimeUtils;
import com.chungpr0.bookhub.modules.auth.entity.Account;
import com.chungpr0.bookhub.modules.auth.repository.AccountRepository;
import com.chungpr0.bookhub.modules.cart.entity.Cart;
import com.chungpr0.bookhub.modules.cart.repository.CartRepository;
import com.chungpr0.bookhub.modules.catalog.entity.Author;
import com.chungpr0.bookhub.modules.catalog.entity.Book;
import com.chungpr0.bookhub.modules.catalog.entity.BookImage;
import com.chungpr0.bookhub.modules.catalog.entity.Category;
import com.chungpr0.bookhub.modules.catalog.entity.Publisher;
import com.chungpr0.bookhub.modules.catalog.entity.Review;
import com.chungpr0.bookhub.modules.catalog.repository.AuthorRepository;
import com.chungpr0.bookhub.modules.catalog.repository.BookRepository;
import com.chungpr0.bookhub.modules.catalog.repository.CategoryRepository;
import com.chungpr0.bookhub.modules.catalog.repository.PublisherRepository;
import com.chungpr0.bookhub.modules.catalog.repository.ReviewRepository;
import com.chungpr0.bookhub.modules.inventory.entity.Supplier;
import com.chungpr0.bookhub.modules.inventory.repository.SupplierRepository;
import com.chungpr0.bookhub.modules.order.entity.PaymentMethod;
import com.chungpr0.bookhub.modules.order.entity.ShippingConfig;
import com.chungpr0.bookhub.modules.order.entity.Voucher;
import com.chungpr0.bookhub.modules.order.enums.PaymentMethodCode;
import com.chungpr0.bookhub.modules.order.enums.VoucherDiscountType;
import com.chungpr0.bookhub.modules.order.enums.VoucherStatus;
import com.chungpr0.bookhub.modules.order.repository.PaymentMethodRepository;
import com.chungpr0.bookhub.modules.order.repository.ShippingConfigRepository;
import com.chungpr0.bookhub.modules.order.repository.VoucherRepository;
import com.chungpr0.bookhub.modules.user.entity.Address;
import com.chungpr0.bookhub.modules.user.entity.Customer;
import com.chungpr0.bookhub.modules.user.entity.PointTransaction;
import com.chungpr0.bookhub.modules.user.entity.Staff;
import com.chungpr0.bookhub.modules.user.repository.AddressRepository;
import com.chungpr0.bookhub.modules.user.repository.CustomerRepository;
import com.chungpr0.bookhub.modules.user.repository.PointTransactionRepository;
import com.chungpr0.bookhub.modules.user.repository.StaffRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bookhub.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements ApplicationRunner {

    private final AccountRepository accountRepository;
    private final StaffRepository staffRepository;
    private final CustomerRepository customerRepository;
    private final AddressRepository addressRepository;
    private final PointTransactionRepository pointTransactionRepository;
    private final CartRepository cartRepository;
    private final CategoryRepository categoryRepository;
    private final AuthorRepository authorRepository;
    private final PublisherRepository publisherRepository;
    private final BookRepository bookRepository;
    private final ReviewRepository reviewRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final ShippingConfigRepository shippingConfigRepository;
    private final VoucherRepository voucherRepository;
    private final SupplierRepository supplierRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        log.info("Checking BookHub seed data...");

        Account adminAccount = seedStaffAccount("0900000001", "Admin@123", Role.ADMIN, "Quản Trị Viên BookHub", "admin@bookhub.vn", null);
        seedStaffAccount("0900000002", "Admin@123", Role.MANAGER, "Trần Minh Quản Lý", "manager@bookhub.vn", adminAccount.getId());
        seedStaffAccount("0900000003", "Admin@123", Role.STAFF, "Lê Thị Nhân Viên", "staff@bookhub.vn", adminAccount.getId());

        Customer goldCustomer = seedCustomerAccount(
                "0988888888",
                "Customer@123",
                "Nguyễn Văn Khách",
                "khachhang@bookhub.vn",
                Gender.MALE,
                LocalDate.of(1998, 5, 15),
                1500,
                6_500_000L,
                CustomerTier.GOLD
        );

        Customer silverCustomer = seedCustomerAccount(
                "0977777777",
                "Customer@123",
                "Trần Thị Độc Giả",
                "docgia@bookhub.vn",
                Gender.FEMALE,
                LocalDate.of(2000, 10, 20),
                420,
                2_600_000L,
                CustomerTier.SILVER
        );

        seedAddressesAndPoints(goldCustomer, silverCustomer, adminAccount.getId());
        seedPaymentMethods();
        seedShippingConfig(adminAccount.getId());
        seedVouchers();
        seedSuppliers();

        if (bookRepository.count() == 0) {
            seedCatalogAndReviews(goldCustomer, silverCustomer, adminAccount.getId());
        }

        log.info("BookHub seed data check completed.");
    }

    private Account seedStaffAccount(String phone, String rawPassword, Role role, String fullName, String email, Long createdBy) {
        return accountRepository.findByUsername(phone).orElseGet(() -> {
            Account account = accountRepository.save(Account.builder()
                    .username(phone)
                    .passwordHash(passwordEncoder.encode(rawPassword))
                    .role(role)
                    .status(AccountStatus.ACTIVE)
                    .tokenVersion(0)
                    .build());

            staffRepository.save(Staff.builder()
                    .account(account)
                    .fullName(fullName)
                    .email(email)
                    .createdBy(createdBy)
                    .build());

            log.info("Seeded {} account: {}", role, phone);
            return account;
        });
    }

    private Customer seedCustomerAccount(
            String phone,
            String rawPassword,
            String fullName,
            String email,
            Gender gender,
            LocalDate birthday,
            int rewardPoints,
            long totalSpent,
            CustomerTier tier
    ) {
        return customerRepository.findByPhone(phone).orElseGet(() -> {
            Account account = accountRepository.findByUsername(phone).orElseGet(() ->
                    accountRepository.save(Account.builder()
                            .username(phone)
                            .passwordHash(passwordEncoder.encode(rawPassword))
                            .role(Role.CUSTOMER)
                            .status(AccountStatus.ACTIVE)
                            .tokenVersion(0)
                            .build())
            );

            Customer customer = customerRepository.save(Customer.builder()
                    .account(account)
                    .fullName(fullName)
                    .phone(phone)
                    .email(email)
                    .gender(gender)
                    .birthday(birthday)
                    .rewardPoints(rewardPoints)
                    .totalSpent(totalSpent)
                    .customerTier(tier)
                    .build());

            cartRepository.save(Cart.builder()
                    .customer(customer)
                    .build());

            log.info("Seeded CUSTOMER account: {} ({})", phone, tier);
            return customer;
        });
    }

    private void seedAddressesAndPoints(Customer goldCustomer, Customer silverCustomer, Long adminAccountId) {
        if (addressRepository.countByCustomerId(goldCustomer.getId()) == 0) {
            addressRepository.saveAll(List.of(
                    Address.builder()
                            .customer(goldCustomer)
                            .receiverName("Nguyễn Văn Khách")
                            .receiverPhone("0988888888")
                            .province("Hà Nội")
                            .district("Quận Cầu Giấy")
                            .ward("Phường Dịch Vọng Hậu")
                            .detailAddress("Số 18, Ngõ 2, Đường Trần Thái Tông")
                            .isDefault(true)
                            .build(),
                    Address.builder()
                            .customer(goldCustomer)
                            .receiverName("Nguyễn Văn Khách (Công ty)")
                            .receiverPhone("0988888888")
                            .province("Hà Nội")
                            .district("Quận Nam Từ Liêm")
                            .ward("Phường Mỹ Đình 2")
                            .detailAddress("Tầng 12, Tòa nhà Keangnam Landmark 72")
                            .isDefault(false)
                            .build()
            ));
        }

        if (addressRepository.countByCustomerId(silverCustomer.getId()) == 0) {
            addressRepository.save(Address.builder()
                    .customer(silverCustomer)
                    .receiverName("Trần Thị Độc Giả")
                    .receiverPhone("0977777777")
                    .province("TP. Hồ Chí Minh")
                    .district("Quận 1")
                    .ward("Phường Bến Nghé")
                    .detailAddress("Số 45 Đường Lê Lợi")
                    .isDefault(true)
                    .build());
        }

        if (pointTransactionRepository.count() == 0) {
            pointTransactionRepository.saveAll(List.of(
                    PointTransaction.builder()
                            .customer(goldCustomer)
                            .type(PointTransactionType.EARN)
                            .points(1200)
                            .balanceAfter(1200)
                            .note("Tích điểm từ các đơn hàng mua sách")
                            .build(),
                    PointTransaction.builder()
                            .customer(goldCustomer)
                            .type(PointTransactionType.ADJUST)
                            .points(300)
                            .balanceAfter(1500)
                            .note("Thưởng tri ân thành viên hạng Vàng")
                            .createdBy(adminAccountId)
                            .build(),
                    PointTransaction.builder()
                            .customer(silverCustomer)
                            .type(PointTransactionType.EARN)
                            .points(420)
                            .balanceAfter(420)
                            .note("Tích điểm chào mừng thành viên Bạc")
                            .build()
            ));
        }
    }

    private void seedPaymentMethods() {
        if (paymentMethodRepository.count() > 0) {
            return;
        }
        paymentMethodRepository.saveAll(List.of(
                PaymentMethod.builder()
                        .code(PaymentMethodCode.COD)
                        .name("Thanh toán khi nhận hàng (COD)")
                        .description("Kiểm tra sách và thanh toán tiền mặt trực tiếp cho nhân viên giao hàng.")
                        .isActive(true)
                        .sortOrder(1)
                        .build(),
                PaymentMethod.builder()
                        .code(PaymentMethodCode.VNPAY)
                        .name("Thanh toán trực tuyến VNPAY-QR")
                        .description("Thanh toán nhanh qua ứng dụng ngân hàng, ví VNPAY, thẻ ATM nội địa hoặc thẻ quốc tế.")
                        .isActive(true)
                        .sortOrder(2)
                        .build(),
                PaymentMethod.builder()
                        .code(PaymentMethodCode.BANK_TRANSFER)
                        .name("Chuyển khoản ngân hàng 24/7")
                        .description("Chuyển khoản trực tiếp vào tài khoản BookHub theo mã đơn hàng.")
                        .isActive(true)
                        .sortOrder(3)
                        .bankName("Vietcombank - Chi nhánh Hà Nội")
                        .accountNumber("1029384756")
                        .accountName("CONG TY TNHH SACH BOOKHUB")
                        .transferContentTemplate("BOOKHUB {orderCode}")
                        .build()
        ));
    }

    private void seedShippingConfig(Long adminAccountId) {
        if (shippingConfigRepository.count() > 0) {
            return;
        }
        shippingConfigRepository.save(ShippingConfig.builder()
                .standardBaseFee(30000L)
                .expressBaseFee(45000L)
                .sameDayBaseFee(60000L)
                .freeShippingThreshold(300000L)
                .maxFreeShippingSubsidy(30000L)
                .standardMaxWeightGram(2000)
                .overweightUnitGram(500)
                .overweightSurcharge(5000L)
                .updatedByAccountId(adminAccountId)
                .build());
    }

    private void seedVouchers() {
        if (voucherRepository.count() > 0) {
            return;
        }
        OffsetDateTime now = DateTimeUtils.nowVietnam();
        voucherRepository.saveAll(List.of(
                Voucher.builder()
                        .code("BOOKHUB20K")
                        .name("Giảm 20.000₫ cho đơn từ 150.000₫")
                        .description("Áp dụng cho tất cả đầu sách đang mở bán tại BookHub.")
                        .discountType(VoucherDiscountType.FIXED_AMOUNT)
                        .discountValue(20000L)
                        .minOrderAmount(150000L)
                        .usageLimit(500)
                        .usageLimitPerCustomer(3)
                        .startDate(now.minusDays(5))
                        .expirationDate(now.plusMonths(6))
                        .status(VoucherStatus.ACTIVE)
                        .build(),
                Voucher.builder()
                        .code("SALE15")
                        .name("Giảm 15% tối đa 50.000₫")
                        .description("Ưu đãi mùa đọc sách cho đơn hàng từ 200.000₫ trở lên.")
                        .discountType(VoucherDiscountType.PERCENTAGE)
                        .discountValue(15L)
                        .maxDiscountAmount(50000L)
                        .minOrderAmount(200000L)
                        .usageLimit(200)
                        .usageLimitPerCustomer(2)
                        .startDate(now.minusDays(2))
                        .expirationDate(now.plusMonths(3))
                        .status(VoucherStatus.ACTIVE)
                        .build(),
                Voucher.builder()
                        .code("FREESHIP30")
                        .name("Hỗ trợ vận chuyển 30.000₫")
                        .description("Giảm trực tiếp 30.000₫ cho đơn từ 300.000₫.")
                        .discountType(VoucherDiscountType.FIXED_AMOUNT)
                        .discountValue(30000L)
                        .minOrderAmount(300000L)
                        .usageLimit(1000)
                        .usageLimitPerCustomer(5)
                        .startDate(now.minusDays(1))
                        .expirationDate(now.plusMonths(6))
                        .status(VoucherStatus.ACTIVE)
                        .build()
        ));
    }

    private void seedSuppliers() {
        if (supplierRepository.count() > 0) {
            return;
        }
        supplierRepository.saveAll(List.of(
                Supplier.builder()
                        .name("Công ty CP Phát hành Sách FAHASA")
                        .contactName("Nguyễn Hoàng Nam")
                        .phone("02838225798")
                        .email("supply@fahasa.vn")
                        .address("60-62 Lê Lợi, Quận 1, TP. Hồ Chí Minh")
                        .taxCode("0304132047")
                        .build(),
                Supplier.builder()
                        .name("Công ty TNHH Văn hóa & Truyền thông Nhã Nam")
                        .contactName("Trần Thu Hà")
                        .phone("02435146876")
                        .email("b2b@nhanam.vn")
                        .address("59 Đỗ Quang, Cầu Giấy, Hà Nội")
                        .taxCode("0101641517")
                        .build(),
                Supplier.builder()
                        .name("Công ty CP Sách Alpha Books")
                        .contactName("Phạm Quốc Anh")
                        .phone("02437226234")
                        .email("partner@alphabooks.vn")
                        .address("176 Thái Hà, Đống Đa, Hà Nội")
                        .taxCode("0101606020")
                        .build()
        ));
    }

    private void seedCatalogAndReviews(Customer goldCustomer, Customer silverCustomer, Long adminAccountId) {
        // 1. Categories (Tree)
        Category catVanHoc = saveCategory("Văn học", "van-hoc", "Tuyển tập tiểu thuyết, truyện ngắn và văn học kinh điển trong & ngoài nước.", null, 1);
        Category catTieuThuyet = saveCategory("Tiểu thuyết", "tieu-thuyet", "Các tác phẩm tiểu thuyết hiện đại và kinh điển được yêu thích.", catVanHoc, 1);
        Category catTruyenNgan = saveCategory("Truyện ngắn - Tản văn", "truyen-ngan-tan-van", "Những trang viết nhẹ nhàng, sâu lắng về đời sống.", catVanHoc, 2);

        Category catKinhTe = saveCategory("Kinh tế & Quản trị", "kinh-te-quan-tri", "Sách quản trị doanh nghiệp, khởi nghiệp và tài chính cá nhân.", null, 2);
        Category catTaiChinh = saveCategory("Tài chính cá nhân", "tai-chinh-ca-nhan", "Kiến thức quản lý tài chính và đầu tư bền vững.", catKinhTe, 1);

        Category catKyNang = saveCategory("Kỹ năng sống", "ky-nang-song", "Phát triển bản thân, tư duy và nghệ thuật giao tiếp.", null, 3);
        Category catTamLy = saveCategory("Tâm lý - Tư duy", "tam-ly-tu-duy", "Khám phá tâm lý học hành vi và thói quen tích cực.", catKyNang, 1);

        Category catCongNghe = saveCategory("Công nghệ & Khoa học", "cong-nghe-khoa-hoc", "Sách lập trình, kiến trúc phần mềm và khoa học thường thức.", null, 4);
        Category catLapTrinh = saveCategory("Lập trình & CNTT", "lap-trinh-cntt", "Kiến thức kỹ thuật phần mềm chuyên sâu cho lập trình viên.", catCongNghe, 1);

        Category catNgoaiVan = saveCategory("Sách Ngoại Văn", "sach-ngoai-van", "Sách nguyên bản tiếng Anh nhập khẩu chính hãng.", null, 5);

        // 2. Publishers
        Publisher nxbHoiNhaVan = savePublisher("NXB Hội Nhà Văn", "nxb-hoi-nha-van", "65 Nguyễn Du, Hai Bà Trưng, Hà Nội", "https://nxbhoinhavan.vn");
        Publisher nxbTre = savePublisher("NXB Trẻ", "nxb-tre", "161B Lý Chính Thắng, Quận 3, TP. Hồ Chí Minh", "https://nxbtre.com.vn");
        Publisher nxbTongHop = savePublisher("NXB Tổng Hợp TP.HCM", "nxb-tong-hop-tphcm", "62 Nguyễn Thị Minh Khai, Quận 1, TP. Hồ Chí Minh", "https://nxbhcm.com.vn");
        Publisher nxbTheGioi = savePublisher("NXB Thế Giới", "nxb-the-gioi", "46 Trần Hưng Đạo, Hoàn Kiếm, Hà Nội", "https://thegioipublishers.vn");
        Publisher oReilly = savePublisher("O'Reilly Media", "oreilly-media", "Sebastopol, California, USA", "https://www.oreilly.com");

        // 3. Authors
        Author pauloCoelho = saveAuthor("Paulo Coelho", "paulo-coelho", "Tiểu thuyết gia nổi tiếng người Brazil, tác giả của kiệt tác Nhà Giả Kim đã được dịch ra hơn 80 ngôn ngữ.", null);
        Author nguyenNhatAnh = saveAuthor("Nguyễn Nhật Ánh", "nguyen-nhat-anh", "Nhà văn Việt Nam được nhiều thế hệ độc giả yêu mến với các tác phẩm về tuổi học trò.", null);
        Author daleCarnegie = saveAuthor("Dale Carnegie", "dale-carnegie", "Nhà văn và diễn giả người Mỹ, tác giả của Đắc Nhân Tâm và Quẳng Gánh Lo Đi Mà Vui Sống.", null);
        Author jamesClear = saveAuthor("James Clear", "james-clear", "Tác giả và diễn giả chuyên sâu về thói quen, ra quyết định và cải thiện bản thân liên tục.", null);
        Author morganHousel = saveAuthor("Morgan Housel", "morgan-housel", "Chuyên gia tài chính hành vi và tác giả cuốn sách bán chạy Tâm Lý Học Về Tiền.", null);
        Author robertMartin = saveAuthor("Robert C. Martin", "robert-c-martin", "Kỹ sư phần mềm kỳ cựu (Uncle Bob), tác giả của Clean Code và Clean Architecture.", null);
        Author harukiMurakami = saveAuthor("Haruki Murakami", "haruki-murakami", "Nhà văn đương đại hàng đầu Nhật Bản với phong cách hiện thực huyền ảo đặc sắc.", null);
        Author yuvalHarari = saveAuthor("Yuval Noah Harari", "yuval-noah-harari", "Sử gia người Israel, tác giả bộ sách Sapiens - Lược Sử Loài Người.", null);

        // 4. Books
        List<Book> seededBooks = new ArrayList<>();
        seededBooks.add(saveBook(
                "9786045629870", "Nhà Giả Kim", "nha-gia-kim",
                catTieuThuyet, nxbHoiNhaVan, List.of(pauloCoelho),
                "Lê Chu Cầu", 2020, "VI", 228, CoverType.PAPERBACK, "13 x 20.5 cm", 260,
                79000L, 63200L, 84, 10, 5320, 4.9, 2,
                "Tiểu thuyết Nhà Giả Kim kể về hành trình theo đuổi vận mệnh và giấc mơ của chàng chăn cừu Santiago từ Tây Ban Nha đến Kim Tự Tháp Ai Cập.",
                List.of(
                        "https://images.unsplash.com/photo-1544947950-fa07a98d237f?w=600",
                        "https://images.unsplash.com/photo-1512820790803-83ca734da794?w=600"
                )
        ));

        seededBooks.add(saveBook(
                "9786041145672", "Mắt Biếc", "mat-biec",
                catTieuThuyet, nxbTre, List.of(nguyenNhatAnh),
                null, 2021, "VI", 300, CoverType.PAPERBACK, "13 x 20 cm", 310,
                110000L, 88000L, 65, 10, 4180, 4.8, 1,
                "Câu chuyện tình đơn phương sâu lắng của Ngạn dành cho Hà Lan — cô bạn gái có đôi mắt biếc từ làng Đo Đo mộc mạc.",
                List.of("https://images.unsplash.com/photo-1495446815901-a7297e633e8d?w=600")
        ));

        seededBooks.add(saveBook(
                "9786041098765", "Cho Tôi Xin Một Vé Đi Tuổi Thơ", "cho-toi-xin-mot-ve-di-tuoi-tho",
                catTruyenNgan, nxbTre, List.of(nguyenNhatAnh),
                null, 2022, "VI", 208, CoverType.PAPERBACK, "13 x 20 cm", 230,
                85000L, 68000L, 42, 10, 3290, 4.7, 0,
                "Một chuyến tàu trở về thế giới tuổi thơ trong trẻo, hài hước và đầy hoài niệm qua góc nhìn của cậu bé Mùi.",
                List.of("https://images.unsplash.com/photo-1476275466078-4007374efbbe?w=600")
        ));

        seededBooks.add(saveBook(
                "9786043351234", "Đắc Nhân Tâm (Bìa Cứng)", "dac-nhan-tam-bia-cung",
                catTamLy, nxbTongHop, List.of(daleCarnegie),
                "Nguyễn Hiến Lê", 2023, "VI", 320, CoverType.HARDCOVER, "14.5 x 20.5 cm", 420,
                148000L, 118000L, 120, 15, 8910, 4.9, 1,
                "Nghệ thuật thu phục lòng người và giao tiếp ứng xử kinh điển đã thay đổi cuộc sống của hàng triệu độc giả trên toàn thế giới.",
                List.of("https://images.unsplash.com/photo-1589829085413-56de8ae18c73?w=600")
        ));

        seededBooks.add(saveBook(
                "9786043652211", "Atomic Habits - Thay Đổi Tí Hon Hiệu Quả Bất Ngờ", "atomic-habits-thay-doi-ti-hon",
                catTamLy, nxbTheGioi, List.of(jamesClear),
                "Trần Đình Đạt", 2023, "VI", 384, CoverType.PAPERBACK, "14 x 20.5 cm", 410,
                189000L, 149000L, 54, 10, 6120, 4.9, 0,
                "Hệ thống 4 quy luật khoa học giúp xây dựng thói quen tốt và loại bỏ thói quen xấu chỉ với 1% cải thiện mỗi ngày.",
                List.of("https://images.unsplash.com/photo-1543002588-bfa74002ed7e?w=600")
        ));

        seededBooks.add(saveBook(
                "9786043456789", "Tâm Lý Học Về Tiền", "tam-ly-hoc-ve-tien",
                catTaiChinh, nxbTheGioi, List.of(morganHousel),
                "Minh Đức", 2022, "VI", 384, CoverType.PAPERBACK, "14 x 20.5 cm", 390,
                189000L, 151000L, 8, 10, 4750, 4.8, 0,
                "19 câu chuyện ngắn khám phá những cách con người suy nghĩ về tiền bạc, đầu tư và hạnh phúc tài chính.",
                List.of("https://images.unsplash.com/photo-1553729459-efe14ef6055d?w=600")
        ));

        seededBooks.add(saveBook(
                "9786045699112", "Rừng Na Uy", "rung-na-uy",
                catTieuThuyet, nxbHoiNhaVan, List.of(harukiMurakami),
                "Trịnh Lữ", 2021, "VI", 552, CoverType.PAPERBACK, "14 x 20.5 cm", 540,
                165000L, 132000L, 35, 10, 2890, 4.6, 0,
                "Kiệt tác văn học Nhật Bản về tình yêu, sự mất mát và tuổi trẻ của Toru Watanabe giữa Tokyo thập niên 1960.",
                List.of("https://images.unsplash.com/photo-1519682337058-a94d519337bc?w=600")
        ));

        seededBooks.add(saveBook(
                "9786043188899", "Sapiens: Lược Sử Loài Người (Bìa Cứng)", "sapiens-luoc-su-loai-nguoi",
                catCongNghe, nxbTheGioi, List.of(yuvalHarari),
                "Nguyễn Thủy Chung", 2023, "VI", 560, CoverType.HARDCOVER, "16 x 24 cm", 780,
                299000L, 239000L, 27, 10, 3910, 4.9, 0,
                "Hành trình 70.000 năm tiến hóa của loài Homo Sapiens từ săn bắt hái lượm đến kỷ nguyên công nghệ hiện đại.",
                List.of("https://images.unsplash.com/photo-1532012197267-da84d127e765?w=600")
        ));

        seededBooks.add(saveBook(
                "9780132350884", "Clean Code: A Handbook of Agile Software Craftsmanship", "clean-code-agile-software",
                catLapTrinh, oReilly, List.of(robertMartin),
                null, 2021, "EN", 464, CoverType.PAPERBACK, "17.8 x 23.4 cm", 690,
                520000L, 459000L, 18, 10, 1840, 4.9, 0,
                "The definitive guide to writing readable, maintainable, and clean software code by Robert C. Martin.",
                List.of("https://images.unsplash.com/photo-1516979187457-637abb4f9353?w=600")
        ));

        seededBooks.add(saveBook(
                "9780134494166", "Clean Architecture: A Craftsman's Guide", "clean-architecture-craftsman-guide",
                catLapTrinh, oReilly, List.of(robertMartin),
                null, 2022, "EN", 432, CoverType.HARDCOVER, "17.8 x 23.4 cm", 720,
                560000L, 489000L, 6, 10, 1210, 4.8, 0,
                "Practical software architecture principles for building scalable, testable, and decoupled enterprise systems.",
                List.of("https://images.unsplash.com/photo-1524995997946-a1c2e315a42f?w=600")
        ));

        seededBooks.add(saveBook(
                "9780062315007", "The Alchemist (English Edition)", "the-alchemist-english-edition",
                catNgoaiVan, oReilly, List.of(pauloCoelho),
                null, 2020, "EN", 208, CoverType.PAPERBACK, "13.5 x 20.3 cm", 240,
                260000L, 215000L, 22, 10, 960, 4.8, 0,
                "Paulo Coelho's enchanting international bestseller about listening to your heart and following your dreams.",
                List.of("https://images.unsplash.com/photo-1541963463532-d68292c34b19?w=600")
        ));

        seededBooks.add(saveBook(
                "9786045699228", "Kafka Bên Bờ Biển (Phiên Bản Giới Hạn)", "kafka-ben-bo-bien-gioi-han",
                catTieuThuyet, nxbHoiNhaVan, List.of(harukiMurakami),
                "Dương Tường", 2022, "VI", 612, CoverType.HARDCOVER, "15 x 22 cm", 680,
                245000L, 219000L, 0, 10, 1520, 4.7, 0,
                "Phiên bản bìa cứng giới hạn của tiểu thuyết Kafka Bên Bờ Biển — hiện đang tạm hết hàng chờ tái bản.",
                List.of("https://images.unsplash.com/photo-1507842217343-583bb7270b66?w=600")
        ));

        // 5. Sample Public Reviews (with Admin Reply)
        if (reviewRepository.count() == 0 && !seededBooks.isEmpty()) {
            Book nhaGiaKim = seededBooks.get(0);
            Book matBiec = seededBooks.get(1);
            Book dacNhanTam = seededBooks.get(3);

            OffsetDateTime now = DateTimeUtils.nowVietnam();
            reviewRepository.saveAll(List.of(
                    Review.builder()
                            .customer(goldCustomer)
                            .orderId(1001L)
                            .book(nhaGiaKim)
                            .rating(5)
                            .content("Sách đóng gói rất cẩn thận, không móp góc. Bản dịch mượt mà, đọc đi đọc lại vẫn thấy rất nhiều ý nghĩa!")
                            .status(ReviewStatus.VISIBLE)
                            .adminReply("BookHub cảm ơn bạn đã ủng hộ và chia sẻ cảm nhận tuyệt vời! Chúc bạn có những giờ đọc sách thật thư giãn.")
                            .repliedBy(adminAccountId)
                            .repliedAt(now.minusHours(6))
                            .build(),
                    Review.builder()
                            .customer(silverCustomer)
                            .orderId(1002L)
                            .book(nhaGiaKim)
                            .rating(5)
                            .content("Giao hàng cực nhanh trong 24h, giấy in đẹp và thơm mùi sách mới.")
                            .status(ReviewStatus.VISIBLE)
                            .build(),
                    Review.builder()
                            .customer(goldCustomer)
                            .orderId(1003L)
                            .book(matBiec)
                            .rating(5)
                            .content("Tác phẩm kinh điển của bác Nguyễn Nhật Ánh, bìa tái bản lần này thiết kế rất tinh tế.")
                            .status(ReviewStatus.VISIBLE)
                            .build(),
                    Review.builder()
                            .customer(silverCustomer)
                            .orderId(1004L)
                            .book(dacNhanTam)
                            .rating(5)
                            .content("Bản bìa cứng cầm rất chắc tay, xứng đáng có trên kệ sách của mọi người.")
                            .status(ReviewStatus.VISIBLE)
                            .build()
            ));
        }

        log.info("Seeded {} sample books, categories, authors, publishers, and reviews.", seededBooks.size());
    }

    private Category saveCategory(String name, String slug, String description, Category parent, int sortOrder) {
        return categoryRepository.findBySlug(slug).orElseGet(() ->
                categoryRepository.save(Category.builder()
                        .name(name)
                        .slug(slug)
                        .description(description)
                        .parent(parent)
                        .sortOrder(sortOrder)
                        .build())
        );
    }

    private Publisher savePublisher(String name, String slug, String address, String website) {
        return publisherRepository.findBySlug(slug).orElseGet(() ->
                publisherRepository.save(Publisher.builder()
                        .name(name)
                        .slug(slug)
                        .address(address)
                        .website(website)
                        .build())
        );
    }

    private Author saveAuthor(String name, String slug, String biography, String avatarUrl) {
        return authorRepository.findBySlug(slug).orElseGet(() ->
                authorRepository.save(Author.builder()
                        .name(name)
                        .slug(slug)
                        .biography(biography)
                        .avatarUrl(avatarUrl)
                        .build())
        );
    }

    private Book saveBook(
            String isbn,
            String title,
            String slug,
            Category category,
            Publisher publisher,
            List<Author> authors,
            String translator,
            Integer publicationYear,
            String language,
            Integer pageCount,
            CoverType coverType,
            String dimensions,
            Integer weightGram,
            Long originalPrice,
            Long salePrice,
            int stockQuantity,
            int lowStockThreshold,
            int soldCount,
            Double avgRating,
            int reviewCount,
            String description,
            List<String> imageUrls
    ) {
        return bookRepository.findBySlug(slug).orElseGet(() -> {
            Book book = Book.builder()
                    .isbn(isbn)
                    .title(title)
                    .slug(slug)
                    .category(category)
                    .publisher(publisher)
                    .authors(new ArrayList<>(authors))
                    .translator(translator)
                    .publicationYear(publicationYear)
                    .language(language)
                    .pageCount(pageCount)
                    .coverType(coverType)
                    .dimensions(dimensions)
                    .weightGram(weightGram)
                    .originalPrice(originalPrice)
                    .salePrice(salePrice)
                    .stockQuantity(stockQuantity)
                    .lowStockThreshold(lowStockThreshold)
                    .soldCount(soldCount)
                    .avgRating(avgRating)
                    .reviewCount(reviewCount)
                    .description(description)
                    .status(BookStatus.ACTIVE)
                    .build();

            for (int i = 0; i < imageUrls.size(); i++) {
                book.getImages().add(BookImage.builder()
                        .book(book)
                        .url(imageUrls.get(i))
                        .sortOrder(i)
                        .build());
            }

            return bookRepository.save(book);
        });
    }
}
