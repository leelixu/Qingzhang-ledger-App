package com.qingzhang.ledger.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.pow
import kotlin.math.roundToLong

private data class MortgageResult(
    val isEqualInterest: Boolean,
    val monthly: Long,        // 等额本息：每月月供；等额本金：首月月供（分）
    val lastMonthly: Long,    // 等额本金：末月月供（分）
    val monthlyDecrease: Long,// 等额本金：每月递减（分）
    val totalInterest: Long,
    val totalPay: Long,
)

@Composable
fun MortgageScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var loanType by remember { mutableStateOf(0) }      // 0 商业贷款 / 1 公积金贷款
    var repayType by remember { mutableStateOf(0) }     // 0 等额本息 / 1 等额本金
    var amountText by remember { mutableStateOf("100") }// 万元
    var yearsText by remember { mutableStateOf("30") }
    var rateText by remember { mutableStateOf("3.10") }
    var result by remember { mutableStateOf<MortgageResult?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowNavy.copy(alpha = 0.85f),
                    0.30f to GlowNavy.copy(alpha = 0.28f),
                    0.52f to Bg.copy(alpha = 0f),
                )
            )
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BackHeader(title = "房贷计算器", onBack = onBack)

            Text("纯本地计算，不联网、不上传输入内容。利率可按实际贷款合同修改。", color = TextDimC, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))

            PillTabs(
                options = listOf(0 to "商业贷款", 1 to "公积金贷款"),
                selected = loanType,
                onSelect = {
                    if (it != loanType) {
                        loanType = it
                        rateText = if (it == 0) "3.10" else "2.60"
                        result = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            QCard(padding = 16.dp) {
                Text("贷款金额（万元）", color = TextDimC, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                QTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(10) },
                    placeholder = "例如 100",
                    keyboardType = KeyboardType.Decimal,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("贷款年限（年）", color = TextDimC, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        QTextField(
                            value = yearsText,
                            onValueChange = { yearsText = it.filter { ch -> ch.isDigit() }.take(2) },
                            placeholder = "例如 30",
                            keyboardType = KeyboardType.Number,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("年利率（%）", color = TextDimC, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        QTextField(
                            value = rateText,
                            onValueChange = { rateText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) },
                            placeholder = "例如 3.10",
                            keyboardType = KeyboardType.Decimal,
                        )
                    }
                }
            }

            PillTabs(
                options = listOf(0 to "等额本息", 1 to "等额本金"),
                selected = repayType,
                onSelect = {
                    if (it != repayType) {
                        repayType = it
                        result = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            QButton(
                text = "计算",
                onClick = {
                    val wan = amountText.toDoubleOrNull()
                    val years = yearsText.toDoubleOrNull()
                    val rate = rateText.toDoubleOrNull()
                    if (wan == null || wan <= 0.0 || years == null || years < 1.0 || rate == null || rate < 0.0) {
                        Toast.makeText(ctx, "请输入正确的贷款金额、年限和利率", Toast.LENGTH_SHORT).show()
                    } else {
                        result = calcMortgage(wan * 10000.0, years.toInt(), rate, repayType == 0)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            result?.let { r ->
                QCard(padding = 18.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (r.isEqualInterest) "每月月供" else "首月月供",
                            color = TextDimC,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(if (loanType == 0) "商业贷款" else "公积金贷款", color = TextFaintC, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    SplitAmount(cents = r.monthly, color = TextMainC, intSize = 32.sp)
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))
                    if (r.isEqualInterest) {
                        InfoRow("贷款类型", "等额本息（每月还款额相同）")
                        Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))
                    } else {
                        InfoRow("首月月供", formatMoney(r.monthly))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))
                        InfoRow("末月月供", formatMoney(r.lastMonthly))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))
                        InfoRow("每月递减", formatMoney(r.monthlyDecrease))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))
                    }
                    InfoRow("支付总利息", formatMoney(r.totalInterest), AmberC)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))
                    InfoRow("还款总额", formatMoney(r.totalPay), TextMainC)
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun calcMortgage(principal: Double, years: Int, annualRatePct: Double, equalInterest: Boolean): MortgageResult? {
    val n = years * 12
    if (principal <= 0.0 || n <= 0) return null
    val r = annualRatePct / 100.0 / 12.0
    fun cents(v: Double): Long = (v * 100.0).roundToLong()
    return if (equalInterest) {
        val monthly = if (r == 0.0) principal / n else principal * r * (1 + r).pow(n) / ((1 + r).pow(n) - 1)
        val total = monthly * n
        MortgageResult(true, cents(monthly), 0L, 0L, cents(total - principal), cents(total))
    } else {
        val first = principal / n + principal * r
        val last = principal / n + principal * r / n
        val decrease = principal * r / n
        val totalInterest = principal * r * (n + 1) / 2.0
        val total = principal + totalInterest
        MortgageResult(false, cents(first), cents(last), cents(decrease), cents(totalInterest), cents(total))
    }
}