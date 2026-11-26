package me.projects.AiModel.DTO;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserCredituseDTO {
    private String Userid;
    private BigDecimal Credit;
    private String activityId;

    public UserCredituseDTO(String userid, BigDecimal credit) {
        this.Userid = userid;
        this.Credit = credit;
    }
}
