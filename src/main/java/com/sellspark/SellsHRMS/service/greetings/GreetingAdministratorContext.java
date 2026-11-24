package com.sellspark.SellsHRMS.service.greetings;

import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;

public record GreetingAdministratorContext(User user, Organisation organisation) {
}
