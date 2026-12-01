package vn.rikkei.cinemabox.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** DTO đầu vào khi tạo khách hàng mới. */
public class CreateCustomerRequest {

    @NotBlank(message = "Họ tên không được để trống")
    @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
    private String fullName;

    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không đúng định dạng")
    @Size(max = 150, message = "Email tối đa 150 ký tự")
    private String email;

    @Pattern(regexp = "^0\\d{9}$", message = "Số điện thoại phải gồm đúng 10 chữ số, bắt đầu bằng 0")
    private String phone;

    @Pattern(regexp = "^(STANDARD|GOLD)$", message = "Hạng thành viên chỉ nhận STANDARD hoặc GOLD")
    private String memberLevel;

    public CreateCustomerRequest() {
    }

    public CreateCustomerRequest(String fullName, String email, String phone, String memberLevel) {
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.memberLevel = memberLevel;
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getMemberLevel() { return memberLevel; }
    public void setMemberLevel(String memberLevel) { this.memberLevel = memberLevel; }
}
