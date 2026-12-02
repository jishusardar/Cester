package me.projects.AICodeTesting.Dto.RequestDTO;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UserChatRequest {
    private String code;
    private String userInput;
}
